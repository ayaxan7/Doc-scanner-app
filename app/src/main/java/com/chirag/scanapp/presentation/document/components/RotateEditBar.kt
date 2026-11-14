package com.chirag.scanapp.presentation.document.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chirag.scanapp.R
import com.chirag.scanapp.presentation.theme.InactiveGray
import com.chirag.scanapp.presentation.theme.PrimaryBlue
import kotlin.math.roundToInt

enum class RotateControl {
    ANGLE,
    ZOOM,
}

/**
 * Rotate & Edit bar shown directly above the bottom Toolbar.
 *
 * Contains 4 items:
 * - Flip (mirrors horizontally)
 * - Rotate (rotates 90° clockwise)
 * - Angle (toggles angle slider)
 * - Zoom (toggles zoom slider)
 *
 * Below the icons, if Angle or Zoom is selected, shows a continuous slider.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RotateEditBar(
    activeControl: RotateControl?,
    onSelectControl: (RotateControl?) -> Unit,
    angle: Float,
    onAngleChange: (Float) -> Unit,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    onFlip: () -> Unit,
    onRotate90: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 4 icons row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Flip
            RotateOptionItem(
                iconRes = R.drawable.ic_flip,
                label = "Flip",
                isSelected = false,
                onClick = onFlip,
            )

            // Rotate 90°
            RotateOptionItem(
                iconRes = R.drawable.ic_rotate,
                label = "Rotate",
                isSelected = false,
                onClick = onRotate90,
            )

            // Angle
            RotateOptionItem(
                iconRes = R.drawable.ic_angle,
                label = "Angle",
                isSelected = activeControl == RotateControl.ANGLE,
                onClick = {
                    onSelectControl(if (activeControl == RotateControl.ANGLE) null else RotateControl.ANGLE)
                },
            )

            // Zoom
            RotateOptionItem(
                iconRes = R.drawable.ic_zoom,
                label = "Zoom",
                isSelected = activeControl == RotateControl.ZOOM,
                onClick = {
                    onSelectControl(if (activeControl == RotateControl.ZOOM) null else RotateControl.ZOOM)
                },
            )
        }

//        Spacer(modifier = Modifier.height(14.dp))

        // Slider section (when Angle or Zoom is active)
        when (activeControl) {
            RotateControl.ANGLE -> {
                SliderWithThumbLabel(
                    value = angle,
                    valueRange = -180f..180f,
                    onValueChange = onAngleChange,
                    formatLabel = { "${it.roundToInt()}°" },
                    startLabel = "-180°",
                    endLabel = "+180°",
                )
            }

            RotateControl.ZOOM -> {
                SliderWithThumbLabel(
                    value = zoom,
                    valueRange = 0.5f..3f,
                    onValueChange = onZoomChange,
                    formatLabel = { "%.2fx".format(it) },
                    startLabel = "0.5x",
                    endLabel = "3.0x",
                )
            }

            null -> {
                // If neither Angle nor Zoom is selected, collapse slider
            }
        }
    }
}

@Composable
private fun RotateOptionItem(
    iconRes: Int,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (isSelected) PrimaryBlue else InactiveGray
    val labelColor = if (isSelected) PrimaryBlue else InactiveGray

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(32.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = labelColor,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SliderWithThumbLabel(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    formatLabel: (Float) -> String,
    startLabel: String? = null,
    endLabel: String? = null,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (startLabel != null) {
                Text(
                    text = startLabel,
                    fontSize = 11.sp,
                    color = InactiveGray,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = PrimaryBlue,
                    activeTrackColor = PrimaryBlue,
                    inactiveTrackColor = Color(0xFFE2E8F0),
                ),
                thumb = {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .padding(start = 2.dp, end = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                        ) {
                            SliderDefaults.Thumb(
                                interactionSource = remember { MutableInteractionSource() },
                                colors = SliderDefaults.colors(thumbColor = PrimaryBlue),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                },
                track = { sliderState ->
                    SliderDefaults.Track(
                        sliderState = sliderState,
                        colors = SliderDefaults.colors(
                            activeTrackColor = PrimaryBlue,
                            inactiveTrackColor = Color(0xFFE2E8F0),
                        ),
                        modifier = Modifier.height(3.dp),
                    )
                },
                modifier = Modifier.weight(1f),
            )
            if (endLabel != null) {
                Text(
                    text = endLabel,
                    fontSize = 11.sp,
                    color = InactiveGray,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        Text(
            text = formatLabel(value),
            fontSize = 14.sp,
            color = PrimaryBlue,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

