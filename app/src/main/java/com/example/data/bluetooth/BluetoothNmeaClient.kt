package com.example.data.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.domain.NmeaFix
import com.example.domain.NmeaParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.UUID

data class PairedBtDevice(
    val name: String,
    val address: String,
)

sealed interface BtStreamEvent {
    data class Connected(val deviceName: String) : BtStreamEvent
    data class Fix(val fix: NmeaFix) : BtStreamEvent
    data class Error(val message: String) : BtStreamEvent
    data object Disconnected : BtStreamEvent
}

object BluetoothNmeaClient {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun hasConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun listPairedDevices(context: Context): List<PairedBtDevice> {
        if (!hasConnectPermission(context)) return emptyList()
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            ?: return emptyList()
        val adapter = btManager.adapter ?: return emptyList()
        if (!adapter.isEnabled) return emptyList()
        return runCatching {
            adapter.bondedDevices
                .orEmpty()
                .map { dev ->
                    PairedBtDevice(
                        name = dev.name?.takeIf { it.isNotBlank() } ?: "GNSS Receiver",
                        address = dev.address,
                    )
                }
                .sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
    }

    @SuppressLint("MissingPermission")
    fun streamNmeaFixes(context: Context, deviceAddress: String): Flow<BtStreamEvent> = callbackFlow {
        if (!hasConnectPermission(context)) {
            trySend(BtStreamEvent.Error("Bluetooth permission not granted."))
            close()
            return@callbackFlow
        }
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            trySend(BtStreamEvent.Error("Turn on Bluetooth to connect RTK-GNSS."))
            close()
            return@callbackFlow
        }

        val device: BluetoothDevice? = runCatching { adapter.getRemoteDevice(deviceAddress) }.getOrNull()
        if (device == null) {
            trySend(BtStreamEvent.Error("Selected Bluetooth device not found."))
            close()
            return@callbackFlow
        }

        var socket: BluetoothSocket? = null
        try {
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            runCatching { adapter.cancelDiscovery() }
            socket.connect()
            val label = device.name?.takeIf { it.isNotBlank() } ?: deviceAddress
            trySend(BtStreamEvent.Connected(label))

            val reader = BufferedReader(InputStreamReader(socket.inputStream))
            while (socket.isConnected) {
                val line = reader.readLine() ?: break
                val fix = NmeaParser.parseSentence(line)
                if (fix != null) {
                    trySend(BtStreamEvent.Fix(fix))
                }
            }
            trySend(BtStreamEvent.Disconnected)
        } catch (e: Exception) {
            trySend(BtStreamEvent.Error(e.localizedMessage ?: "Failed to read NMEA stream"))
        } finally {
            runCatching { socket?.close() }
        }
        awaitClose {
            runCatching { socket?.close() }
        }
    }.flowOn(Dispatchers.IO)
}
