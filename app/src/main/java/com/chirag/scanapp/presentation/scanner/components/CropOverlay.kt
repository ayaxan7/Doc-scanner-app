package com.chirag.scanapp.presentation.scanner.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

/**
 * Free-form or aspect-ratio quadrilateral crop overlay drawn on top of the [imageRect]
 * (the FitCenter destination of the captured photo inside the parent).
 *
 * Node positions are kept in normalized image coordinates (0..1) so they
 * survive layout changes. Corner nodes are styled as solid blue handles.
 */
@Composable
fun CropOverlay(
    modifier: Modifier = Modifier,
    imageRect: Rect,
    initialNormalizedNodes: List<Offset>,
    onNodesChanged: (List<Offset>) -> Unit
) {
    val nodes = remember { mutableStateListOf<Offset>().apply { addAll(initialNormalizedNodes) } }
    var draggingIndex by remember { mutableStateOf(-1) }

    LaunchedEffect(initialNormalizedNodes) {
        if (nodes != initialNormalizedNodes && initialNormalizedNodes.size == 4) {
            nodes.clear()
            nodes.addAll(initialNormalizedNodes)
        }
    }

    val lineColor = Color(0xFF1E40AF) // PrimaryBlue
    val maskColor = Color(0x33000000)
    val nodeColor = Color(0xFF1E40AF) // Solid blue handle
    val touchRadius = 48.dp
    val nodeRadius = 12.dp

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(imageRect) {
                if (imageRect.width <= 0f || imageRect.height <= 0f) return@pointerInput
                val touch = touchRadius.toPx()
                detectDragGestures(
                    onDragStart = { offset ->
                        draggingIndex = nodes.indices.minByOrNull { i ->
                            val n = toCanvas(nodes[i], imageRect)
                            hypot(n.x - offset.x, n.y - offset.y)
                        } ?: -1
                        if (draggingIndex >= 0 &&
                            hypot(
                                toCanvas(nodes[draggingIndex], imageRect).x - offset.x,
                                toCanvas(nodes[draggingIndex], imageRect).y - offset.y
                            ) > touch * 1.6f
                        ) {
                            draggingIndex = -1
                        }
                    },
                    onDragEnd = { draggingIndex = -1 },
                    onDragCancel = { draggingIndex = -1 },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val i = draggingIndex
                        if (i !in nodes.indices) return@detectDragGestures
                        val current = toCanvas(nodes[i], imageRect)
                        val next = Offset(
                            (current.x + dragAmount.x).coerceIn(imageRect.left, imageRect.right),
                            (current.y + dragAmount.y).coerceIn(imageRect.top, imageRect.bottom)
                        )
                        nodes[i] = fromCanvas(next, imageRect)
                        onNodesChanged(nodes.toList())
                    }
                )
            }
    ) {
        if (imageRect.width <= 0f || imageRect.height <= 0f || nodes.size < 4) return@Canvas

        val canvasQuad = nodes.map { toCanvas(it, imageRect) }

        // Dim everything outside the quad.
        val quadPath = Path().apply {
            moveTo(canvasQuad[0].x, canvasQuad[0].y)
            for (i in 1 until 4) lineTo(canvasQuad[i].x, canvasQuad[i].y)
            close()
        }
        clipPath(quadPath, clipOp = ClipOp.Difference) {
            drawRect(color = maskColor, size = size)
        }

        // Quad outline.
        drawPath(
            path = quadPath,
            color = lineColor.copy(alpha = 0.85f),
            style = Stroke(width = 2.dp.toPx())
        )

        // Corner nodes with inner highlight and solid blue circle.
        val r = nodeRadius.toPx()
        canvasQuad.forEachIndexed { i, p ->
            // Outer white halo
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = r + 2.dp.toPx(),
                center = p
            )
            // Solid blue thumb
            drawCircle(
                color = nodeColor,
                radius = r,
                center = p
            )
            // Active dragging ring
            if (i == draggingIndex) {
                drawCircle(
                    color = Color.White,
                    radius = r + 4.dp.toPx(),
                    center = p,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
    }
}

private fun toCanvas(normalized: Offset, imageRect: Rect): Offset =
    Offset(
        imageRect.left + normalized.x * imageRect.width,
        imageRect.top + normalized.y * imageRect.height
    )

private fun fromCanvas(canvasPoint: Offset, imageRect: Rect): Offset =
    Offset(
        ((canvasPoint.x - imageRect.left) / imageRect.width).coerceIn(0f, 1f),
        ((canvasPoint.y - imageRect.top) / imageRect.height).coerceIn(0f, 1f)
    )

