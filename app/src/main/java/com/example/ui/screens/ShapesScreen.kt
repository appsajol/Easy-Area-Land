package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.AreaUnit
import com.example.domain.PlanarMath
import com.example.domain.ShapeComputationResult
import com.example.domain.UnitRegistry
import androidx.compose.ui.draw.clip
import com.example.ui.components.SaveMeasurementDialog
import com.example.ui.theme.DaylightHeroBrush
import com.example.ui.theme.DaylightScreenBrush
import com.example.ui.theme.IndigoDark
import com.example.ui.theme.IndigoLightContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.IndigoTintBorder
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class PlotShapeType(val label: String) {
    SQUARE("Square"),
    RECTANGLE("Rectangle"),
    TRIANGLE("Triangle"),
    TRAPEZOID("Trapezoid"),
    CIRCLE("Circle"),
    IRREGULAR("Irregular (N-Corner)"),
}

@Composable
fun ShapesScreen(
    allAreaUnits: List<AreaUnit>,
    preferredUnitId: String,
    onSaveToLogs: (title: String, areaSqMeters: Double, perimeterMeters: Double) -> Unit,
) {
    var selectedShape by remember { mutableStateOf(PlotShapeType.RECTANGLE) }
    var showSaveDialog by remember { mutableStateOf(false) }

    // Standard Shape Inputs (in feet)
    var sqSide by remember { mutableStateOf("50") }
    var rectLength by remember { mutableStateOf("66") }
    var rectWidth by remember { mutableStateOf("33") }
    var triUseThreeSides by remember { mutableStateOf(true) }
    var triA by remember { mutableStateOf("40") }
    var triB by remember { mutableStateOf("50") }
    var triC by remember { mutableStateOf("60") }
    var triBase by remember { mutableStateOf("60") }
    var triHeight by remember { mutableStateOf("40") }
    var trapTop by remember { mutableStateOf("40") }
    var trapBottom by remember { mutableStateOf("60") }
    var trapHeight by remember { mutableStateOf("35") }
    var circleRadius by remember { mutableStateOf("30") }

    // Irregular N-corner plot inputs
    var cornerCount by remember { mutableIntStateOf(4) }
    val irregularSides = remember { mutableStateListOf("50", "40", "55", "42", "30", "30", "30", "30", "30", "30") }
    val irregularDiagonals = remember { mutableStateListOf("65", "60", "58", "55", "52", "50", "48") }

    val result: ShapeComputationResult = remember(
        selectedShape, sqSide, rectLength, rectWidth,
        triUseThreeSides, triA, triB, triC, triBase, triHeight,
        trapTop, trapBottom, trapHeight, circleRadius,
        cornerCount, irregularSides.toList(), irregularDiagonals.toList(),
    ) {
        when (selectedShape) {
            PlotShapeType.SQUARE -> PlanarMath.computeSquare(sqSide.toDoubleOrNull() ?: 0.0)
            PlotShapeType.RECTANGLE -> PlanarMath.computeRectangle(
                rectLength.toDoubleOrNull() ?: 0.0,
                rectWidth.toDoubleOrNull() ?: 0.0,
            )
            PlotShapeType.TRIANGLE -> if (triUseThreeSides) {
                PlanarMath.computeTriangleThreeSides(
                    triA.toDoubleOrNull() ?: 0.0,
                    triB.toDoubleOrNull() ?: 0.0,
                    triC.toDoubleOrNull() ?: 0.0,
                )
            } else {
                PlanarMath.computeTriangleBaseHeight(
                    triBase.toDoubleOrNull() ?: 0.0,
                    triHeight.toDoubleOrNull() ?: 0.0,
                )
            }
            PlotShapeType.TRAPEZOID -> PlanarMath.computeTrapezoid(
                trapTop.toDoubleOrNull() ?: 0.0,
                trapBottom.toDoubleOrNull() ?: 0.0,
                trapHeight.toDoubleOrNull() ?: 0.0,
            )
            PlotShapeType.CIRCLE -> PlanarMath.computeCircle(circleRadius.toDoubleOrNull() ?: 0.0)
            PlotShapeType.IRREGULAR -> {
                val sides = (0 until cornerCount).map { irregularSides[it].toDoubleOrNull() ?: 0.0 }
                val diags = (0 until (cornerCount - 3).coerceAtLeast(0)).map {
                    irregularDiagonals[it].toDoubleOrNull() ?: 0.0
                }
                PlanarMath.computeIrregularPolygon(sides, diags)
            }
        }
    }

    val customUnits = remember(allAreaUnits) { allAreaUnits.filter { it.isCustom } }
    val preferredUnit = remember(preferredUnitId, customUnits) {
        UnitRegistry.findAreaUnit(preferredUnitId, customUnits)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DaylightScreenBrush)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = "Geometric Plot Calculator",
            style = MaterialTheme.typography.headlineSmall,
            color = SlateInk900,
        )
        Text(
            text = "Compute exact plot areas in feet and convert to all land units",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateInk500,
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlotShapeType.entries.forEach { shape ->
                FilterChip(
                    selected = selectedShape == shape,
                    onClick = { selectedShape = shape },
                    label = { Text(shape.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SurfaceWhite,
                        labelColor = SlateInk600,
                        selectedContainerColor = IndigoPrimary,
                        selectedLabelColor = SurfaceWhite,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedShape == shape,
                        borderColor = SlateBorder,
                        selectedBorderColor = IndigoPrimary,
                    ),
                    modifier = Modifier.testTag("shape_chip_${shape.name.lowercase()}"),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Input Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            border = BorderStroke(1.dp, SlateBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                when (selectedShape) {
                    PlotShapeType.SQUARE -> {
                        FeetInputField("Side Length (ft)", sqSide, { sqSide = it }, "shape_sq_side")
                    }

                    PlotShapeType.RECTANGLE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            FeetInputField("Length (ft)", rectLength, { rectLength = it }, "shape_rect_len", Modifier.weight(1f))
                            FeetInputField("Width (ft)", rectWidth, { rectWidth = it }, "shape_rect_wid", Modifier.weight(1f))
                        }
                    }

                    PlotShapeType.TRIANGLE -> {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = triUseThreeSides,
                                onClick = { triUseThreeSides = true },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                            ) {
                                Text("3 Sides (Heron)")
                            }
                            SegmentedButton(
                                selected = !triUseThreeSides,
                                onClick = { triUseThreeSides = false },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                            ) {
                                Text("Base & Height")
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        if (triUseThreeSides) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FeetInputField("Side A (ft)", triA, { triA = it }, "shape_tri_a", Modifier.weight(1f))
                                FeetInputField("Side B (ft)", triB, { triB = it }, "shape_tri_b", Modifier.weight(1f))
                                FeetInputField("Side C (ft)", triC, { triC = it }, "shape_tri_c", Modifier.weight(1f))
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FeetInputField("Base (ft)", triBase, { triBase = it }, "shape_tri_base", Modifier.weight(1f))
                                FeetInputField("Height (ft)", triHeight, { triHeight = it }, "shape_tri_height", Modifier.weight(1f))
                            }
                        }
                    }

                    PlotShapeType.TRAPEZOID -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FeetInputField("Top (ft)", trapTop, { trapTop = it }, "shape_trap_top", Modifier.weight(1f))
                            FeetInputField("Bottom (ft)", trapBottom, { trapBottom = it }, "shape_trap_bottom", Modifier.weight(1f))
                            FeetInputField("Height (ft)", trapHeight, { trapHeight = it }, "shape_trap_height", Modifier.weight(1f))
                        }
                    }

                    PlotShapeType.CIRCLE -> {
                        FeetInputField("Radius (ft)", circleRadius, { circleRadius = it }, "shape_circle_radius")
                    }

                    PlotShapeType.IRREGULAR -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text("Corners: $cornerCount", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${cornerCount - 2} triangles via ${cornerCount - 3} diagonals from Corner 1",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SlateInk500,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (cornerCount > 3) cornerCount-- },
                                    enabled = cornerCount > 3,
                                    modifier = Modifier.testTag("irregular_minus_corner"),
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease corners")
                                }
                                Text(
                                    text = "$cornerCount",
                                    style = TabularReadoutStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                )
                                IconButton(
                                    onClick = { if (cornerCount < 10) cornerCount++ },
                                    enabled = cornerCount < 10,
                                    modifier = Modifier.testTag("irregular_plus_corner"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase corners")
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        // Triangulation Diagram
                        IrregularTriangulationDiagram(cornerCount = cornerCount)
                        Spacer(Modifier.height(12.dp))

                        Text("Boundary Sides (ft)", style = MaterialTheme.typography.labelLarge, color = IndigoPrimary)
                        Spacer(Modifier.height(6.dp))
                        for (rowStart in 0 until cornerCount step 2) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(bottom = 8.dp),
                            ) {
                                FeetInputField(
                                    label = "Side ${rowStart + 1} (C${rowStart + 1}–C${((rowStart + 1) % cornerCount) + 1})",
                                    value = irregularSides[rowStart],
                                    onValueChange = { irregularSides[rowStart] = it },
                                    testTag = "irregular_side_${rowStart + 1}",
                                    modifier = Modifier.weight(1f),
                                )
                                if (rowStart + 1 < cornerCount) {
                                    val idx2 = rowStart + 1
                                    FeetInputField(
                                        label = "Side ${idx2 + 1} (C${idx2 + 1}–C${((idx2 + 1) % cornerCount) + 1})",
                                        value = irregularSides[idx2],
                                        onValueChange = { irregularSides[idx2] = it },
                                        testTag = "irregular_side_${idx2 + 1}",
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        if (cornerCount > 3) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Diagonals from Corner 1 (ft)",
                                style = MaterialTheme.typography.labelLarge,
                                color = IndigoPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            for (dStart in 0 until (cornerCount - 3) step 2) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(bottom = 8.dp),
                                ) {
                                    FeetInputField(
                                        label = "Diag ${dStart + 1} (C1–C${dStart + 3})",
                                        value = irregularDiagonals[dStart],
                                        onValueChange = { irregularDiagonals[dStart] = it },
                                        testTag = "irregular_diag_${dStart + 1}",
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (dStart + 1 < cornerCount - 3) {
                                        val dIdx2 = dStart + 1
                                        FeetInputField(
                                            label = "Diag ${dIdx2 + 1} (C1–C${dIdx2 + 3})",
                                            value = irregularDiagonals[dIdx2],
                                            onValueChange = { irregularDiagonals[dIdx2] = it },
                                            testTag = "irregular_diag_${dIdx2 + 1}",
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                if (result.errorMessage != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RoseSoft,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = result.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = RoseDanger,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Luminous Daylight Result Hero Card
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
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CALCULATED AREA",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = IndigoPrimary,
                            letterSpacing = 1.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${UnitRegistry.formatCompact(result.areaSqFeet)} ft²",
                            style = TabularReadoutStyle.copy(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = SlateInk900,
                            ),
                        )
                        Spacer(Modifier.height(4.dp))
                        val prefVal = UnitRegistry.convertAreaFromSqMeters(result.areaSqMeters, preferredUnit)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SurfaceWhite,
                            border = BorderStroke(1.dp, IndigoLightContainer),
                        ) {
                            Text(
                                text = "= ${UnitRegistry.formatCompact(prefVal)} ${preferredUnit.symbol}",
                                style = TabularReadoutStyle.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IndigoDark,
                                ),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(Modifier.width(10.dp))

                    Button(
                        onClick = { showSaveDialog = true },
                        enabled = result.errorMessage == null && result.areaSqFeet > 0.0,
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("shape_save_button"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                }

                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = IndigoTintBorder.copy(alpha = 0.7f))
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Perimeter", style = MaterialTheme.typography.bodyMedium, color = SlateInk600)
                    Text(
                        text = "${UnitRegistry.formatCompact(result.perimeterFeet)} ft (${UnitRegistry.formatCompact(result.perimeterMeters)} m)",
                        style = TabularReadoutStyle.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateInk900,
                        ),
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Live All-Units Breakdown
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
            border = BorderStroke(1.dp, SlateBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Live Unit Breakdown", style = MaterialTheme.typography.titleMedium, color = SlateInk900)
                Spacer(Modifier.height(10.dp))

                allAreaUnits.forEachIndexed { index, unit ->
                    val converted = UnitRegistry.convertAreaFromSqMeters(result.areaSqMeters, unit)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = unit.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateInk600,
                        )
                        Text(
                            text = "${UnitRegistry.formatCompact(converted)} ${unit.symbol}",
                            style = TabularReadoutStyle.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateInk900,
                            ),
                        )
                    }
                    if (index < allAreaUnits.lastIndex) {
                        HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveMeasurementDialog(
            defaultTitle = "${selectedShape.label} Plot",
            onConfirm = { title ->
                showSaveDialog = false
                onSaveToLogs(title, result.areaSqMeters, result.perimeterMeters)
            },
            onDismiss = { showSaveDialog = false },
        )
    }
}

@Composable
private fun FeetInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it) },
        label = { Text(label, maxLines = 1) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier.testTag(testTag),
    )
}

@Composable
private fun IrregularTriangulationDiagram(cornerCount: Int) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = IndigoSoft,
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(14.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val rx = size.width * 0.38f
                val ry = size.height * 0.42f

                val vertices = List(cornerCount) { i ->
                    val angle = -PI / 2.0 + (2.0 * PI * i / cornerCount)
                    Offset(
                        x = cx + (rx * cos(angle)).toFloat(),
                        y = cy + (ry * sin(angle)).toFloat(),
                    )
                }

                // Diagonals from vertex 0
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                for (k in 2 until cornerCount - 1) {
                    drawLine(
                        color = IndigoPrimary.copy(alpha = 0.7f),
                        start = vertices[0],
                        end = vertices[k],
                        strokeWidth = 3f,
                        pathEffect = dashEffect,
                    )
                }

                val outline = Path().apply {
                    moveTo(vertices.first().x, vertices.first().y)
                    vertices.drop(1).forEach { lineTo(it.x, it.y) }
                    close()
                }
                drawPath(
                    path = outline,
                    color = IndigoPrimary,
                    style = Stroke(width = 4f, cap = StrokeCap.Round),
                )

                vertices.forEachIndexed { idx, pt ->
                    drawCircle(
                        color = if (idx == 0) IndigoPrimary else SurfaceWhite,
                        radius = 8f,
                        center = pt,
                    )
                    drawCircle(
                        color = IndigoPrimary,
                        radius = 8f,
                        center = pt,
                        style = Stroke(width = 3f),
                    )
                }
            }
        }
    }
}
