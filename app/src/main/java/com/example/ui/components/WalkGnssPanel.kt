package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GnssFixInfo
import com.example.data.WalkMeasureConfig
import com.example.data.bluetooth.BluetoothNmeaClient
import com.example.data.bluetooth.PairedBtDevice
import com.example.domain.UnitRegistry
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle

@Composable
fun WalkGnssPanel(
    config: WalkMeasureConfig,
    latestFix: GnssFixInfo?,
    averagingProgress: Int,
    onToggleWalk: () -> Unit,
    onUpdateMaxAccuracy: (Float) -> Unit,
    onUpdateMinStep: (Double) -> Unit,
    onAverageCornerClick: () -> Unit,
    onConnectBtDevice: (PairedBtDevice) -> Unit,
    onDisconnectBt: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showBtPicker by remember { mutableStateOf(false) }
    var pairedDevices by remember { mutableStateOf<List<PairedBtDevice>>(emptyList()) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { grants ->
            val ok = grants.values.any { it } || BluetoothNmeaClient.hasConnectPermission(context)
            if (ok) {
                pairedDevices = BluetoothNmeaClient.listPairedDevices(context)
                showBtPicker = true
            } else {
                onMessage("Bluetooth permission required for external RTK-GNSS.")
            }
        }
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, SlateBorder),
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.DirectionsWalk, contentDescription = null, tint = IndigoPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text("Walk-to-Measure & RTK-GNSS", style = MaterialTheme.typography.titleSmall, color = SlateInk900)
                        val fixText = if (latestFix != null) {
                            "${latestFix.sourceLabel} • ${latestFix.fixQualityLabel} • ±${UnitRegistry.formatValue(latestFix.accuracyMeters.toDouble(), 1)}m"
                        } else {
                            "Waiting for GNSS fix..."
                        }
                        Text(
                            text = fixText,
                            style = TabularReadoutStyle.copy(fontSize = 11.sp, color = IndigoPrimary),
                        )
                    }
                }

                Button(
                    onClick = onToggleWalk,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (config.isWalking) RoseDanger else IndigoPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("walk_measure_toggle"),
                ) {
                    Icon(
                        imageVector = if (config.isWalking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (config.isWalking) "Stop" else "Start")
                }
            }

            Spacer(Modifier.height(8.dp))

            // Accuracy Filter & Min Step Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Filter:", style = MaterialTheme.typography.labelSmall, color = SlateInk600)
                listOf(5f, 10f, 20f).forEach { acc ->
                    FilterChip(
                        selected = config.maxAccuracyMeters == acc,
                        onClick = { onUpdateMaxAccuracy(acc) },
                        label = { Text("≤${acc.toInt()}m", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IndigoSoft,
                            selectedLabelColor = IndigoPrimary,
                        ),
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text("Step:", style = MaterialTheme.typography.labelSmall, color = SlateInk600)
                listOf(2.0, 3.0, 5.0).forEach { step ->
                    FilterChip(
                        selected = config.minStepMeters == step,
                        onClick = { onUpdateMinStep(step) },
                        label = { Text("${step.toInt()}m", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IndigoSoft,
                            selectedLabelColor = IndigoPrimary,
                        ),
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onAverageCornerClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("gnss_average_corner_button"),
                ) {
                    Icon(Icons.Rounded.GpsFixed, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (averagingProgress in 1..4) "Averaging ($averagingProgress/5)..."
                        else "Avg Corner (5x)",
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (config.useExternalRtk) {
                            onDisconnectBt()
                        } else if (BluetoothNmeaClient.hasConnectPermission(context)) {
                            pairedDevices = BluetoothNmeaClient.listPairedDevices(context)
                            showBtPicker = true
                        } else {
                            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                arrayOf(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                arrayOf(Manifest.permission.BLUETOOTH)
                            }
                            btPermissionLauncher.launch(perms)
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    colors = if (config.useExternalRtk) {
                        ButtonDefaults.outlinedButtonColors(
                            containerColor = EmeraldSoft,
                            contentColor = EmeraldSuccess,
                        )
                    } else {
                        ButtonDefaults.outlinedButtonColors()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bt_rtk_connect_button"),
                ) {
                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (config.useExternalRtk) {
                            config.connectedDeviceName ?: "Disconnect BT"
                        } else {
                            "RTK-GNSS (BT)"
                        },
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }

    if (showBtPicker) {
        AlertDialog(
            onDismissRequest = { showBtPicker = false },
            containerColor = SurfaceWhite,
            title = { Text("Select Bluetooth RTK-GNSS Receiver", color = SlateInk900) },
            text = {
                if (pairedDevices.isEmpty()) {
                    Text(
                        "No paired Bluetooth devices found. Pair your external NMEA RTK-GNSS receiver in Android Bluetooth Settings first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateInk600,
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(pairedDevices, key = { it.address }) { dev ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SlateSurfaceVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBtPicker = false
                                        onConnectBtDevice(dev)
                                    },
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(dev.name, style = MaterialTheme.typography.titleSmall, color = SlateInk900, fontWeight = FontWeight.SemiBold)
                                    Text(dev.address, style = MaterialTheme.typography.labelSmall, color = SlateInk500)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBtPicker = false }) {
                    Text("Close")
                }
            },
        )
    }
}
