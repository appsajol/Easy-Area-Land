package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AreaUnit
import com.example.domain.UnitRegistry
import com.example.ui.components.InWindowPickerController
import com.example.ui.components.InWindowPickerHost
import com.example.ui.components.LocalInWindowPicker
import com.example.ui.components.PickerOption
import com.example.ui.components.rememberInWindowPickerController
import com.example.ui.theme.DaylightHeroBrush
import com.example.ui.theme.DaylightScreenBrush
import com.example.ui.theme.IndigoDark
import com.example.ui.theme.IndigoLightContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.IndigoTintBorder
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle

@Composable
fun ConverterScreen(
    allAreaUnits: List<AreaUnit>,
    preferredUnitId: String,
) {
    var inputText by remember { mutableStateOf("1") }
    var fromUnitId by remember(preferredUnitId) { mutableStateOf(preferredUnitId) }
    var toUnitId by remember { mutableStateOf("sqft") }

    val customUnits = remember(allAreaUnits) { allAreaUnits.filter { it.isCustom } }
    val fromUnit = remember(fromUnitId, customUnits) { UnitRegistry.findAreaUnit(fromUnitId, customUnits) }
    val toUnit = remember(toUnitId, customUnits) { UnitRegistry.findAreaUnit(toUnitId, customUnits) }

    val inputVal = inputText.toDoubleOrNull() ?: 0.0
    val convertedVal = UnitRegistry.convertArea(inputVal, fromUnit, toUnit)
    val oneUnitRatio = UnitRegistry.convertArea(1.0, fromUnit, toUnit)
    val totalSqMeters = inputVal * fromUnit.sqMetersFactor
    val ambientPicker = LocalInWindowPicker.current
    val localPicker = if (ambientPicker == null) rememberInWindowPickerController() else null
    val activePicker = ambientPicker ?: localPicker!!

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DaylightScreenBrush)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
        Text(
            text = "Land Unit Converter",
            style = MaterialTheme.typography.headlineSmall,
            color = SlateInk900,
        )
        Text(
            text = "Exact international-foot conversions for regional & global units",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateInk500,
        )

        Spacer(Modifier.height(14.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            border = BorderStroke(1.dp, SlateBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("Area Value") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("converter_input"),
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UnitDropdownSelector(
                        label = "From",
                        selectedUnit = fromUnit,
                        units = allAreaUnits,
                        picker = activePicker,
                        onSelect = { fromUnitId = it.id },
                        modifier = Modifier.weight(1f),
                        testTag = "converter_from_dropdown",
                    )

                    FilledTonalIconButton(
                        onClick = {
                            val tmp = fromUnitId
                            fromUnitId = toUnitId
                            toUnitId = tmp
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = IndigoSoft,
                            contentColor = IndigoPrimary,
                        ),
                        modifier = Modifier
                            .padding(top = 14.dp)
                            .testTag("converter_swap_button"),
                    ) {
                        Icon(Icons.Rounded.SwapVert, contentDescription = "Swap units")
                    }

                    UnitDropdownSelector(
                        label = "To",
                        selectedUnit = toUnit,
                        units = allAreaUnits,
                        picker = activePicker,
                        onSelect = { toUnitId = it.id },
                        modifier = Modifier.weight(1f),
                        testTag = "converter_to_dropdown",
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Luminous Daylight Result Display
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SurfaceWhite,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, IndigoTintBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DaylightHeroBrush)
                    .padding(20.dp),
            ) {
                Text(
                    text = "CONVERTED RESULT",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = IndigoPrimary,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${UnitRegistry.formatCompact(convertedVal)} ${toUnit.symbol}",
                    style = TabularReadoutStyle.copy(
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateInk900,
                    ),
                    modifier = Modifier.testTag("converter_result_text"),
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, IndigoLightContainer),
                ) {
                    Text(
                        text = "1 ${fromUnit.name} = ${UnitRegistry.formatCompact(oneUnitRatio)} ${toUnit.symbol}",
                        style = TabularReadoutStyle.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IndigoDark,
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${UnitRegistry.formatCompact(inputVal)} ${fromUnit.symbol} = ${UnitRegistry.formatCompact(totalSqMeters)} m²",
                    style = TabularReadoutStyle.copy(fontSize = 12.sp, color = SlateInk600),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            border = BorderStroke(1.dp, SlateBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "All Equivalents for ${UnitRegistry.formatCompact(inputVal)} ${fromUnit.symbol}",
                    style = MaterialTheme.typography.titleMedium,
                    color = SlateInk900,
                )
                Spacer(Modifier.height(10.dp))
                allAreaUnits.forEachIndexed { idx, unit ->
                    val valInUnit = UnitRegistry.convertArea(inputVal, fromUnit, unit)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(unit.name, style = MaterialTheme.typography.bodyMedium, color = SlateInk600)
                        Text(
                            text = "${UnitRegistry.formatCompact(valInUnit)} ${unit.symbol}",
                            style = TabularReadoutStyle.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateInk900,
                            ),
                        )
                    }
                    if (idx < allAreaUnits.lastIndex) {
                        HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))
                    }
                }
            }
        }
        }

        if (localPicker != null) {
            InWindowPickerHost(controller = localPicker)
        }
    }
}

@Composable
private fun UnitDropdownSelector(
    label: String,
    selectedUnit: AreaUnit,
    units: List<AreaUnit>,
    picker: InWindowPickerController,
    onSelect: (AreaUnit) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = SlateInk500)
        Spacer(Modifier.height(4.dp))
        Surface(
            onClick = {
                picker.show(
                    title = "Select $label Unit",
                    subtitle = "Choose area unit for conversion",
                    options = units.map { unit ->
                        PickerOption(
                            id = unit.id,
                            title = unit.name,
                            badge = unit.symbol,
                            subtitle = if (unit.isCustom) "Custom unit" else "",
                        )
                    },
                    selectedId = selectedUnit.id,
                    onSelect = { selectedId ->
                        units.firstOrNull { it.id == selectedId }?.let(onSelect)
                    },
                )
            },
            shape = RoundedCornerShape(12.dp),
            color = IndigoSoft,
            border = BorderStroke(1.dp, IndigoLightContainer),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selectedUnit.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = SlateInk900,
                        maxLines = 1,
                    )
                    Text(
                        text = selectedUnit.symbol,
                        style = TabularReadoutStyle.copy(fontSize = 11.sp, color = IndigoPrimary),
                    )
                }
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = IndigoPrimary)
            }
        }
    }
}
