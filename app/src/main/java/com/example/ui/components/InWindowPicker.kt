package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.IndigoLightContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.IndigoTintBorder
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk400
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TabularReadoutStyle

data class PickerOption(
    val id: String,
    val title: String,
    val badge: String = "",
    val subtitle: String = "",
)

data class PickerRequest(
    val title: String,
    val subtitle: String? = null,
    val options: List<PickerOption>,
    val selectedId: String,
    val onSelect: (String) -> Unit,
)

@Stable
class InWindowPickerController {
    var activeRequest by mutableStateOf<PickerRequest?>(null)
        private set

    fun show(
        title: String,
        subtitle: String? = null,
        options: List<PickerOption>,
        selectedId: String,
        onSelect: (String) -> Unit,
    ) {
        activeRequest = PickerRequest(
            title = title,
            subtitle = subtitle,
            options = options,
            selectedId = selectedId,
            onSelect = onSelect,
        )
    }

    fun dismiss() {
        activeRequest = null
    }
}

val LocalInWindowPicker = compositionLocalOf<InWindowPickerController?> { null }

@Composable
fun rememberInWindowPickerController(): InWindowPickerController {
    return remember { InWindowPickerController() }
}

/**
 * In-window Material 3 selection modal rendered directly inside the Activity's own window.
 * Avoids Android Popup / Pop-Up Window surface creation & BLASTBufferQueue teardown races.
 */
@Composable
fun InWindowPickerHost(
    controller: InWindowPickerController,
    modifier: Modifier = Modifier,
) {
    val request = controller.activeRequest
    var lastRequest by remember { mutableStateOf<PickerRequest?>(null) }
    if (request != null) {
        lastRequest = request
    }

    BackHandler(enabled = request != null) {
        controller.dismiss()
    }

    AnimatedVisibility(
        visible = request != null,
        enter = fadeIn(animationSpec = tween(150)),
        exit = fadeOut(animationSpec = tween(120)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(100f),
    ) {
        val current = request ?: lastRequest ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.40f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { controller.dismiss() },
                )
                .systemBarsPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                border = BorderStroke(1.dp, IndigoTintBorder),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 390.dp)
                    .heightIn(max = 520.dp)
                    .animateEnterExit(
                        enter = scaleIn(initialScale = 0.94f, animationSpec = tween(150)),
                        exit = scaleOut(targetScale = 0.96f, animationSpec = tween(120)),
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { /* consume inside card clicks */ },
                    )
                    .testTag("in_window_picker_card"),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = current.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = SlateInk900,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!current.subtitle.isNullOrBlank()) {
                                Text(
                                    text = current.subtitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SlateInk500,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(
                            onClick = { controller.dismiss() },
                            modifier = Modifier.testTag("in_window_picker_close"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close selector",
                                tint = SlateInk500,
                            )
                        }
                    }

                    HorizontalDivider(color = SlateBorder)

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(current.options, key = { it.id }) { option ->
                            val isSelected = option.id == current.selectedId
                            Surface(
                                onClick = {
                                    controller.dismiss()
                                    current.onSelect(option.id)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) IndigoSoft else SurfaceWhite,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) IndigoPrimary else SlateBorder,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("picker_option_${option.id}"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = if (isSelected) {
                                                Icons.Rounded.CheckCircle
                                            } else {
                                                Icons.Rounded.RadioButtonUnchecked
                                            },
                                            contentDescription = null,
                                            tint = if (isSelected) IndigoPrimary else SlateInk400,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = option.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                ),
                                                color = if (isSelected) IndigoPrimary else SlateInk900,
                                            )
                                            if (option.subtitle.isNotBlank()) {
                                                Text(
                                                    text = option.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SlateInk500,
                                                )
                                            }
                                        }
                                    }

                                    if (option.badge.isNotBlank()) {
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isSelected) IndigoPrimary else IndigoSoft,
                                            border = BorderStroke(
                                                0.75.dp,
                                                if (isSelected) IndigoPrimary else IndigoLightContainer,
                                            ),
                                        ) {
                                            Text(
                                                text = option.badge,
                                                style = TabularReadoutStyle.copy(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isSelected) SurfaceWhite else IndigoPrimary,
                                                ),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}
