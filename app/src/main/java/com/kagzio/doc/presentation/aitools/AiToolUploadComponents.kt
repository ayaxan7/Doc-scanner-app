package com.kagzio.doc.presentation.aitools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.kagzio.doc.R
import com.kagzio.doc.presentation.components.ToolActionHeight
import com.kagzio.doc.presentation.components.ToolActionShape
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.SecondaryColor
import com.kagzio.doc.presentation.theme.TagBlueBg
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray

internal fun tightStyle(
    size: Int,
    weight: FontWeight = FontWeight.Normal,
    color: Color = TextDark,
    textAlign: TextAlign = TextAlign.Start,
): TextStyle = TextStyle(
    fontSize = size.sp,
    lineHeight = (size + 4).sp,
    fontWeight = weight,
    color = color,
    textAlign = textAlign,
)

internal fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
fun AiToolTopBar(
    title: String,
    onBack: () -> Unit,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    onHelpClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(PrimaryBlue)
            .statusBarsPadding()
            .padding(end = 4.dp, top = 10.dp, bottom = 10.dp),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = title,
            style = tightStyle(18, FontWeight.SemiBold, Color.White),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center),
        )
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!actionText.isNullOrBlank() && onActionClick != null) {
                Text(
                    text = actionText,
                    style = tightStyle(13, FontWeight.SemiBold, Color.White),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onActionClick)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            if (onHelpClick != null) {
                IconButton(onClick = onHelpClick) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_profile_help),
                        contentDescription = "$title guide",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AiToolDropZoneBox(
    subtitle: String,
    buttonLabel: String = "Choose file",
    onChooseFile: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onChooseFile() }
            .padding(2.dp),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawRoundRect(
                color = SecondaryColor,
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(24f, 16f), 0f),
                ),
                cornerRadius = CornerRadius(12.dp.toPx()),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 28.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_drop_file),
                contentDescription = null,
                modifier = Modifier.size(56.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Drop a file to get started",
                style = tightStyle(16, FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = tightStyle(12, color = TextGray, textAlign = TextAlign.Center),
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onChooseFile,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
            ) {
                Text(
                    text = buttonLabel,
                    style = tightStyle(13, FontWeight.SemiBold, Color.White),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Maximum file size: 50MB per file",
                style = tightStyle(11, color = TextGray),
            )
        }
    }
}

@Composable
fun AiToolUploadedFileCard(
    fileName: String,
    fileSizeBytes: Long,
    formatBadge: String,
    onRemove: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(12.dp))
            .background(Color(0xFFF8FAFC))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_merge_pdf_preview_icon),
                contentDescription = null,
                modifier = Modifier.size(36.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = fileName,
                    style = tightStyle(14, FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (fileSizeBytes > 0L) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatFileSize(fileSizeBytes),
                        style = tightStyle(11, color = TextGray),
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFBFDBFE), RoundedCornerShape(12.dp))
                    .background(TagBlueBg)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = formatBadge,
                    style = tightStyle(11, FontWeight.SemiBold, PrimaryBlue),
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove",
                    tint = TextGray,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun AiToolPrimaryBottomButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Button(
            onClick = onClick,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryBlue,
                disabledContainerColor = PrimaryBlue.copy(alpha = 0.4f),
            ),
            shape = ToolActionShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(ToolActionHeight),
        ) {
            Text(
                text = text,
                style = tightStyle(15, FontWeight.SemiBold, Color.White),
            )
        }
    }
}

@Composable
fun <T> AiToolActionPopupButton(
    label: String,
    options: List<Pair<T, String>>,
    filled: Boolean,
    onOptionSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    leadingIconRes: Int? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    var buttonWidth by remember { mutableStateOf(0) }
    val gap = with(density) { 6.dp.roundToPx() }
    val positionProvider = remember(gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val x = anchorBounds.left
                return IntOffset(
                    x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                    (anchorBounds.top - popupContentSize.height - gap).coerceAtLeast(0),
                )
            }
        }
    }

    Box(modifier = modifier.onSizeChanged { buttonWidth = it.width }) {
        if (expanded && buttonWidth > 0) {
            Popup(
                popupPositionProvider = positionProvider,
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                Surface(
                    modifier = Modifier.width(with(density) { buttonWidth.toDp() }),
                    shape = ToolActionShape,
                    color = Color.White,
                    border = BorderStroke(1.dp, PrimaryBlue),
                    shadowElevation = 4.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 4.dp),
                    ) {
                        options.forEach { (value, optionLabel) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = optionLabel,
                                        color = PrimaryBlue,
                                        fontWeight = FontWeight.Medium,
                                    )
                                },
                                onClick = {
                                    expanded = false
                                    onOptionSelected(value)
                                },
                            )
                        }
                    }
                }
            }
        }

        val bg = if (filled) PrimaryBlue else Color.White
        val contentColor = if (filled) Color.White else PrimaryBlue
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ToolActionHeight)
                .clip(ToolActionShape)
                .background(bg, ToolActionShape)
                .then(
                    if (filled) Modifier else Modifier.border(1.dp, PrimaryBlue, ToolActionShape)
                )
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIconRes != null) {
                Icon(
                    painter = painterResource(id = leadingIconRes),
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = tightStyle(14, FontWeight.SemiBold, contentColor),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
