package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.KmlGeometryType
import com.example.data.KmlPlacemarkOverlay
import com.example.data.MapGroundOverlayModel
import com.example.data.UserMapModel
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.IndigoTintBorder
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle
import kotlin.math.roundToInt

@Composable
fun MapOverlayAdjustCard(
    overlay: MapGroundOverlayModel,
    onOpacityChange: (Float, Boolean) -> Unit,
    onRotationChange: (Float, Boolean) -> Unit,
    onToggleAspectLock: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onScaleBy: (Double) -> Unit,
    onFitToView: () -> Unit,
    onExportKmz: () -> Unit,
    onClosePanel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite.copy(alpha = 0.96f),
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, IndigoTintBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (overlay.isLocked) EmeraldSoft else IndigoSoft,
                    ) {
                        Text(
                            text = if (overlay.isLocked) "LOCKED" else "ADJUST",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (overlay.isLocked) EmeraldSuccess else IndigoPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = overlay.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = SlateInk900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleVisibility,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = if (overlay.isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "Toggle overlay visibility",
                            tint = if (overlay.isVisible) IndigoPrimary else SlateInk500,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onFitToView,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusStrong,
                            contentDescription = "Fit overlay to screen",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onExportKmz,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Export KMZ",
                            tint = IndigoPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Surface(
                        onClick = onToggleLock,
                        shape = RoundedCornerShape(10.dp),
                        color = if (overlay.isLocked) EmeraldSoft else IndigoPrimary,
                        modifier = Modifier.testTag("overlay_lock_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (overlay.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (overlay.isLocked) "Unlock overlay" else "Lock overlay",
                                tint = if (overlay.isLocked) EmeraldSuccess else SurfaceWhite,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (overlay.isLocked) "Unlock" else "Lock",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (overlay.isLocked) EmeraldSuccess else SurfaceWhite,
                            )
                        }
                    }
                    IconButton(
                        onClick = onClosePanel,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Minimize overlay controls",
                            tint = SlateInk600,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (!overlay.isLocked) {
                Spacer(Modifier.height(4.dp))

                // Opacity Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Opacity",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateInk600,
                        modifier = Modifier.width(56.dp),
                    )
                    Slider(
                        value = overlay.opacity,
                        onValueChange = { onOpacityChange(it, false) },
                        onValueChangeFinished = { onOpacityChange(overlay.opacity, true) },
                        valueRange = 0.08f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = IndigoPrimary,
                            activeTrackColor = IndigoPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp),
                    )
                    Text(
                        text = "${(overlay.opacity * 100f).roundToInt()}%",
                        style = TabularReadoutStyle.copy(fontSize = 11.sp, color = SlateInk900),
                        modifier = Modifier.width(38.dp),
                    )
                }

                // Rotation Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Rotate",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateInk600,
                        modifier = Modifier.width(56.dp),
                    )
                    Slider(
                        value = overlay.rotationDeg,
                        onValueChange = { onRotationChange(it, false) },
                        onValueChangeFinished = { onRotationChange(overlay.rotationDeg, true) },
                        valueRange = -180f..180f,
                        colors = SliderDefaults.colors(
                            thumbColor = IndigoPrimary,
                            activeTrackColor = IndigoPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp),
                    )
                    Text(
                        text = "${overlay.rotationDeg.roundToInt()}°",
                        style = TabularReadoutStyle.copy(fontSize = 11.sp, color = SlateInk900),
                        modifier = Modifier
                            .width(38.dp)
                            .clickable { onRotationChange(0f, true) },
                    )
                }

                Spacer(Modifier.height(4.dp))

                // Quick Size & Aspect Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = { onScaleBy(0.88) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(30.dp),
                        ) {
                            Icon(Icons.Rounded.ZoomOut, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Smaller", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { onScaleBy(1.14) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(30.dp),
                        ) {
                            Icon(Icons.Rounded.ZoomIn, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Larger", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    FilterChip(
                        selected = overlay.aspectLocked,
                        onClick = onToggleAspectLock,
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.AspectRatio,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                        },
                        label = {
                            Text(
                                if (overlay.aspectLocked) "Aspect Lock" else "Free Stretch",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = IndigoSoft,
                            selectedLabelColor = IndigoPrimary,
                            selectedLeadingIconColor = IndigoPrimary,
                        ),
                        modifier = Modifier.height(30.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapOverlayManagerSheet(
    groundOverlays: List<MapGroundOverlayModel>,
    activeOverlayId: String?,
    kmlPlacemarks: List<KmlPlacemarkOverlay>,
    galleryMaps: List<UserMapModel>,
    hasMeasuredPlots: Boolean,
    onPickImageOverlay: () -> Unit,
    onPickKmlKmz: () -> Unit,
    onOverlayGalleryMap: (UserMapModel) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onToggleOverlayLock: (String) -> Unit,
    onRemoveOverlay: (String) -> Unit,
    onConvertKmlToDaagLayers: () -> Unit,
    onClearKmlPlacemarks: () -> Unit,
    onExportKmz: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "Map Overlay & KML/KMZ",
                    style = MaterialTheme.typography.headlineSmall,
                    color = SlateInk900,
                )
                Text(
                    text = "Place JPG Mouza maps or KML/KMZ files over Satellite imagery and adjust like Google Earth.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateInk500,
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            onPickImageOverlay()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_jpg_overlay_button"),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import JPG/PNG", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onPickKmlKmz()
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pick_kml_kmz_button"),
                    ) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open KML/KMZ", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (groundOverlays.isNotEmpty() || hasMeasuredPlots) {
                item {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onExportKmz()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_kmz_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Overlay & Daag Plots as KMZ (Google Earth)")
                    }
                }
            }

            if (groundOverlays.isNotEmpty()) {
                item {
                    HorizontalDivider(color = SlateBorder)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Active Ground Overlays (${groundOverlays.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = SlateInk900,
                    )
                }

                items(groundOverlays, key = { it.id }) { ov ->
                    val isActive = ov.id == activeOverlayId
                    Card(
                        onClick = {
                            onSelectOverlay(ov.id)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) IndigoSoft else SlateSurfaceVariant,
                        ),
                        border = BorderStroke(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) IndigoPrimary else SlateBorder,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = IndigoPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ov.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SlateInk900,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${ov.sourceType.name} • ${(ov.opacity * 100).roundToInt()}% opacity • ${ov.rotationDeg.roundToInt()}°",
                                    style = TabularReadoutStyle.copy(fontSize = 11.sp, color = SlateInk600),
                                )
                            }
                            IconButton(onClick = { onToggleOverlayLock(ov.id) }) {
                                Icon(
                                    imageVector = if (ov.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    contentDescription = "Lock or unlock overlay",
                                    tint = if (ov.isLocked) EmeraldSuccess else IndigoPrimary,
                                )
                            }
                            IconButton(onClick = { onRemoveOverlay(ov.id) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove overlay",
                                    tint = RoseDanger,
                                )
                            }
                        }
                    }
                }
            }

            if (kmlPlacemarks.isNotEmpty()) {
                val polyCount = kmlPlacemarks.count { it.geometryType == KmlGeometryType.POLYGON }
                item {
                    HorizontalDivider(color = SlateBorder)
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateSurfaceVariant,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Imported KML/KMZ Features (${kmlPlacemarks.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateInk900,
                            )
                            Text(
                                text = "$polyCount polygon(s) • ${kmlPlacemarks.size - polyCount} line/point feature(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateInk600,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (polyCount > 0) {
                                    Button(
                                        onClick = {
                                            onConvertKmlToDaagLayers()
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    ) {
                                        Text("Import as Daag Layers")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onClearKmlPlacemarks,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("Clear KML")
                                }
                            }
                        }
                    }
                }
            }

            if (galleryMaps.isNotEmpty()) {
                item {
                    HorizontalDivider(color = SlateBorder)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Overlay Saved Mouza Blueprint",
                        style = MaterialTheme.typography.titleMedium,
                        color = SlateInk900,
                    )
                }

                items(galleryMaps, key = { it.id }) { map ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SlateSurfaceVariant)
                            .clickable {
                                onOverlayGalleryMap(map)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(IndigoSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = null,
                                tint = IndigoPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = map.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = SlateInk900,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${map.widthPx} × ${map.heightPx} px • Tap to overlay on current map",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateInk500,
                            )
                        }
                    }
                }
            }
        }
    }
}
