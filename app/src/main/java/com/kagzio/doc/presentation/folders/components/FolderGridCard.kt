package com.kagzio.doc.presentation.folders.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.presentation.folders.model.FolderItemUiModel

/**
 * Ensures an accent color has full opacity and doesn't blend into the card background.
 */
private fun resolveSafeAccent(color: Color): Color {
    return if (color.alpha < 0.2f || (color.red == 0f && color.green == 0f && color.blue == 0f && color.alpha == 0f)) {
        Color(0xFF1E40AF)
    } else {
        color.copy(alpha = 1f)
    }
}

/**
 * Draws a colored stroke along the top-left curve, left edge, and bottom-left curve.
 * The stroke is inset by half its width so the OUTER edge perfectly aligns with the card's border.
 */
fun Modifier.drawLeftAccent(
    color: Color,
    cornerRadius: Dp = 16.dp,
    strokeWidth: Dp = 3.5.dp,
): Modifier = drawWithContent {
    drawContent()

    val cardR = cornerRadius.toPx()
    val stroke = strokeWidth.toPx()
    val half = stroke / 2f
    val pathR = (cardR - half).coerceAtLeast(0f)

    val path = Path().apply {
        // Start exactly at the top edge where the curve meets the straight line.
        moveTo(half + pathR, half)

        // Top-left arc: sweep from top edge (270°) around to the left edge (180°).
        arcTo(
            rect = Rect(
                left = half,
                top = half,
                right = half + pathR * 2f,
                bottom = half + pathR * 2f,
            ),
            startAngleDegrees = 270f,
            sweepAngleDegrees = -90f,
            forceMoveTo = false,
        )

        // Straight left edge.
        lineTo(half, size.height - half - pathR)

        // Bottom-left arc: sweep from left edge (180°) around to bottom edge (90°).
        arcTo(
            rect = Rect(
                left = half,
                top = size.height - half - pathR * 2f,
                right = half + pathR * 2f,
                bottom = size.height - half,
            ),
            startAngleDegrees = 180f,
            sweepAngleDegrees = -90f,
            forceMoveTo = false,
        )
        // Path ends exactly where the bottom-left arc meets the bottom edge.
    }

    drawPath(
        path = path,
        color = color,
        style = Stroke(
            width = stroke,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderGridCard(
    item: FolderItemUiModel,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(16.dp)
    val accent = resolveSafeAccent(item.accentColor)
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Color(0xFFEFF1F4))
            .drawLeftAccent(
                color = accent,
                cornerRadius = 16.dp,
                strokeWidth = 3.5.dp,
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick ?: { menuExpanded = true },
            )
            .padding(14.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top row: colored icon box on left, count badge & options on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(id = item.iconRes),
                        contentDescription = item.title,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // File count pill badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .background(accent.copy(alpha = 0.12f))
                            .border(
                                width = 1.dp,
                                color = accent.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(50.dp),
                            )
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.fileCountText,
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

//                    if (onDeleteClick != null || onLongClick != null) {
//                        Spacer(modifier = Modifier.width(4.dp))
//                        Box {
//                            IconButton(
//                                onClick = { menuExpanded = true },
//                                modifier = Modifier.size(26.dp),
//                            ) {
//                                Icon(
//                                    imageVector = Icons.Default.MoreVert,
//                                    contentDescription = "Options",
//                                    tint = Color(0xFF64748B),
//                                    modifier = Modifier.size(18.dp),
//                                )
//                            }
//
//                            DropdownMenu(
//                                expanded = menuExpanded,
//                                onDismissRequest = { menuExpanded = false },
//                            ) {
//                                DropdownMenuItem(
//                                    text = { Text("Delete Folder", color = Color(0xFFDC2626)) },
//                                    leadingIcon = {
//                                        Icon(
//                                            imageVector = Icons.Default.Delete,
//                                            contentDescription = null,
//                                            tint = Color(0xFFDC2626),
//                                        )
//                                    },
//                                    onClick = {
//                                        menuExpanded = false
//                                        if (onDeleteClick != null) {
//                                            onDeleteClick()
//                                        } else {
//                                            onLongClick?.invoke()
//                                        }
//                                    },
//                                )
//                            }
//                        }
//                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Title
            Text(
                text = item.title,
                color = accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Subtitle / update time
            Text(
                text = item.updatedText,
                color = Color(0xFF6B7280),
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}