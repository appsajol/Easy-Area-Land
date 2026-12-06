package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.CustomUnitModel
import com.example.data.LabelColorOption
import com.example.data.UserPreferencesModel
import com.example.data.auth.GoogleAuthManager
import com.example.data.repository.CloudSyncStatus
import com.example.domain.AreaUnit
import com.example.ui.theme.DaylightScreenBrush
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle
import com.google.firebase.auth.FirebaseUser

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    authUser: FirebaseUser?,
    syncStatus: CloudSyncStatus,
    preferences: UserPreferencesModel,
    allAreaUnits: List<AreaUnit>,
    customUnits: List<CustomUnitModel>,
    onSelectPreferredUnit: (String) -> Unit,
    onSelectLabelColor: (LabelColorOption) -> Unit,
    onAddCustomUnit: (name: String, symbol: String, factorSqMeters: Double) -> Unit,
    onDeleteCustomUnit: (String) -> Unit,
    onManualSyncClick: () -> Unit,
    onExportBackupZip: (Uri) -> Unit,
    onImportBackupZip: (Uri) -> Unit,
    onBeforeSignOut: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isSigningIn by remember { mutableStateOf(false) }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            if (uri != null) onExportBackupZip(uri)
        }
    )
    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) onImportBackupZip(uri)
        }
    )

    var unitName by remember { mutableStateOf("") }
    var unitSymbol by remember { mutableStateOf("") }
    var unitFactor by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DaylightScreenBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = "Settings & Cloud Sync",
            style = MaterialTheme.typography.headlineSmall,
            color = SlateInk900,
        )
        Text(
            text = "Configure default units, edge label styling, custom units, and Firestore backup",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateInk500,
        )

        Spacer(Modifier.height(14.dp))

        // 1. Google Account & Cloud Auto-Sync Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            border = BorderStroke(1.dp, SlateBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = CircleShape,
                            color = if (authUser != null) EmeraldSoft else IndigoSoft,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (authUser != null) Icons.Rounded.CloudDone else Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = if (authUser != null) EmeraldSuccess else IndigoPrimary,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = authUser?.displayName?.takeIf { it.isNotBlank() }
                                    ?: if (authUser != null) "Google Account Connected" else "Offline Mode (Local Only)",
                                style = MaterialTheme.typography.titleMedium,
                                color = SlateInk900,
                            )
                            Text(
                                text = authUser?.email ?: "Sign in with Google to auto-sync logs, units, and maps",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateInk500,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Live Sync Status Pill
                val (statusIcon, statusText, statusBg, statusTint) = when (syncStatus) {
                    is CloudSyncStatus.Synced -> listOf(
                        Icons.Rounded.CloudDone,
                        "Auto-sync active • All data backed up to Firestore",
                        EmeraldSoft,
                        EmeraldSuccess,
                    )
                    CloudSyncStatus.Syncing -> listOf(
                        Icons.Rounded.CloudSync,
                        "Syncing measurements & preferences...",
                        IndigoSoft,
                        IndigoPrimary,
                    )
                    is CloudSyncStatus.SyncError -> listOf(
                        Icons.Rounded.CloudOff,
                        "Sync paused: ${syncStatus.message}",
                        RoseSoft,
                        RoseDanger,
                    )
                    CloudSyncStatus.OfflineLocal -> listOf(
                        Icons.Rounded.CloudOff,
                        "Saved locally on device (Room + DataStore)",
                        SlateSurfaceVariant,
                        SlateInk600,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusBg as Color,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = statusIcon as androidx.compose.ui.graphics.vector.ImageVector,
                            contentDescription = null,
                            tint = statusTint as Color,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = statusText as String,
                            style = MaterialTheme.typography.labelMedium,
                            color = SlateInk900,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (authUser == null) {
                    Button(
                        onClick = {
                            isSigningIn = true
                            GoogleAuthManager.onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = {
                                    isSigningIn = false
                                    onMessage("Signed in! Auto-syncing with Cloud Firestore...")
                                },
                                onAuthError = { err ->
                                    isSigningIn = false
                                    onMessage(err)
                                },
                                onAuthCancelled = {
                                    isSigningIn = false
                                },
                            )
                        },
                        enabled = !isSigningIn,
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_sign_in_button"),
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = SurfaceWhite,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Sign in with Google")
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onManualSyncClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sync_now_button"),
                        ) {
                            Text("Sync Now")
                        }
                        OutlinedButton(
                            onClick = {
                                GoogleAuthManager.signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onBeforeSignOut = { onBeforeSignOut() },
                                    onSignOutComplete = { onMessage("Signed out. Local data stays safe on device.") },
                                )
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseDanger),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Default Preferred Measurement Unit Grid
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Preferred Default Unit",
                    style = MaterialTheme.typography.titleMedium,
                    color = SlateInk900,
                )
                Text(
                    text = "Used as the default unit across Map, Image, Shapes, and Converter",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateInk500,
                )
                Spacer(Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    allAreaUnits.forEach { unit ->
                        val selected = unit.id == preferences.preferredUnitId
                        Surface(
                            onClick = { onSelectPreferredUnit(unit.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) IndigoPrimary else SlateSurfaceVariant,
                            border = BorderStroke(1.dp, if (selected) IndigoPrimary else SlateBorder),
                            modifier = Modifier.testTag("pref_unit_${unit.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = SurfaceWhite,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    text = "${unit.name} (${unit.symbol})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) SurfaceWhite else SlateInk900,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 3. Edge Label Color Picker
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Edge Distance Label Color",
                            style = MaterialTheme.typography.titleMedium,
                            color = SlateInk900,
                        )
                        Text(
                            text = "Color used for floating segment badges on Map & Image",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateInk500,
                        )
                    }
                    // Preview Badge
                    val previewBg = if (preferences.labelColor == LabelColorOption.WHITE ||
                        preferences.labelColor == LabelColorOption.YELLOW
                    ) SlateInk900 else SlateSurfaceVariant
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = previewBg,
                        border = BorderStroke(1.dp, SlateBorder),
                    ) {
                        Text(
                            text = "66.0 ft",
                            style = TabularReadoutStyle.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = preferences.labelColor.color,
                            ),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LabelColorOption.entries.forEach { option ->
                        val isSelected = preferences.labelColor == option
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectLabelColor(option) }
                                .padding(6.dp)
                                .testTag("label_color_${option.name.lowercase()}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(option.color)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.5.dp,
                                        color = if (isSelected) IndigoPrimary else SlateBorder,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "${option.label} selected",
                                        tint = if (option == LabelColorOption.WHITE || option == LabelColorOption.YELLOW) {
                                            SlateInk900
                                        } else {
                                            SurfaceWhite
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) IndigoPrimary else SlateInk600,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 4. Custom Unit Creator
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Custom Measurement Units",
                    style = MaterialTheme.typography.titleMedium,
                    color = SlateInk900,
                )
                Text(
                    text = "Define regional units relative to 1 Square Meter (e.g., 1 Shotok = 40.4686 m²)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateInk500,
                )

                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unitName,
                        onValueChange = { unitName = it.take(40) },
                        label = { Text("Unit Name") },
                        placeholder = { Text("Gonda") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("custom_unit_name_input"),
                    )
                    OutlinedTextField(
                        value = unitSymbol,
                        onValueChange = { unitSymbol = it.take(15) },
                        label = { Text("Symbol") },
                        placeholder = { Text("gonda") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("custom_unit_symbol_input"),
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = unitFactor,
                        onValueChange = { unitFactor = it },
                        label = { Text("Factor in m²") },
                        placeholder = { Text("80.937") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_unit_factor_input"),
                    )
                    Button(
                        onClick = {
                            val factor = unitFactor.toDoubleOrNull() ?: 0.0
                            onAddCustomUnit(unitName, unitSymbol, factor)
                            if (unitName.isNotBlank() && unitSymbol.isNotBlank() && factor > 0.0) {
                                unitName = ""
                                unitSymbol = ""
                                unitFactor = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .testTag("add_custom_unit_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }

                if (customUnits.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = SlateBorder)
                    Spacer(Modifier.height(8.dp))
                    customUnits.forEach { custom ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "${custom.name} (${custom.symbol})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SlateInk900,
                                )
                                Text(
                                    text = "1 ${custom.symbol} = ${custom.sqMetersFactor} m²",
                                    style = TabularReadoutStyle.copy(fontSize = 12.sp, color = IndigoPrimary),
                                )
                            }
                            IconButton(
                                onClick = { onDeleteCustomUnit(custom.id) },
                                modifier = Modifier.testTag("delete_custom_unit_${custom.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete ${custom.name}",
                                    tint = RoseDanger,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 5. Offline Local ZIP Backup & Restore Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = IndigoPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Local ZIP Backup & Restore",
                        style = MaterialTheme.typography.titleMedium,
                        color = SlateInk900,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Back up all saved logs, custom units, settings, and uploaded Mouza maps to a single ZIP file without requiring login.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateInk500,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { exportZipLauncher.launch("EasyArea_Backup_${System.currentTimeMillis() / 1000}.zip") },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_zip_backup_button"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export ZIP")
                    }
                    OutlinedButton(
                        onClick = { importZipLauncher.launch(arrayOf("application/zip", "*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_zip_backup_button"),
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore ZIP")
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.settings_credit),
            style = MaterialTheme.typography.labelSmall,
            color = SlateInk500,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .testTag("settings_made_by_credit"),
        )
    }
}
