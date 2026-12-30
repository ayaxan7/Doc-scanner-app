package com.kagzio.doc.presentation.scanner.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.positionChange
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
import kotlin.math.max
import kotlin.math.min

/**
 * Free-form or aspect-ratio quadrilateral crop overlay drawn on top of the [imageRect]
 * (the FitCenter destination of the captured photo inside the parent).
 *
 * Node positions are kept in normalized image coordinates (0..1) so they
 * survive layout changes. Corner nodes move individual vertices; edge midpoint
 * nodes translate both endpoints of that edge together.
 */
@Composable
fun CropOverlay(
    modifier: Modifier = Modifier,
    imageRect: Rect,
    initialNormalizedNodes: List<Offset>,
    onNodesChanged: (List<Offset>) -> Unit,
    allowPagerSwipes: Boolean = false,
) {
    val nodes = remember { mutableStateListOf<Offset>().apply { addAll(initialNormalizedNodes) } }
    // 0..3 = corner nodes, 4..7 = edge midpoint handles for edges (0,1), (1,2), (2,3), (3,0)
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
    val midNodeRadius = 7.dp

    fun moveHandle(handle: Int, dragAmount: Offset) {
        val i = handle
        if (nodes.size < 4) return
        when (i) {
            in 0 until 4 -> {
                val current = toCanvas(nodes[i], imageRect)
                val next = Offset(
                    (current.x + dragAmount.x).coerceIn(imageRect.left, imageRect.right),
                    (current.y + dragAmount.y).coerceIn(imageRect.top, imageRect.bottom)
                )
                nodes[i] = fromCanvas(next, imageRect)
                onNodesChanged(nodes.toList())
            }
            in 4 until 8 -> {
                val aIdx = i - 4
                val bIdx = (aIdx + 1) % 4
                val pA = toCanvas(nodes[aIdx], imageRect)
                val pB = toCanvas(nodes[bIdx], imageRect)
                // Clamp the shared delta so the edge translates without skewing at borders.
                val minDx = imageRect.left - min(pA.x, pB.x)
                val maxDx = imageRect.right - max(pA.x, pB.x)
                val minDy = imageRect.top - min(pA.y, pB.y)
                val maxDy = imageRect.bottom - max(pA.y, pB.y)
                val dx = dragAmount.x.coerceIn(minDx, maxDx)
                val dy = dragAmount.y.coerceIn(minDy, maxDy)
                val delta = Offset(dx, dy)
                nodes[aIdx] = fromCanvas(pA + delta, imageRect)
                nodes[bIdx] = fromCanvas(pB + delta, imageRect)
                onNodesChanged(nodes.toList())
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(imageRect, allowPagerSwipes) {
                if (imageRect.width <= 0f || imageRect.height <= 0f) return@pointerInput
                val touch = touchRadius.toPx()
                if (allowPagerSwipes) {
                    // Claim only drags that start on a crop handle. Other swipes belong to the pager.
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val handles = nodes.map { toCanvas(it, imageRect) }.let { corners ->
                            corners + corners.indices.map { index ->
                                (corners[index] + corners[(index + 1) % corners.size]) / 2f
                            }
                        }
                        val handle = handles.indices.minByOrNull { (handles[it] - down.position).getDistance() }
                        if (handle != null && (handles[handle] - down.position).getDistance() <= touch) {
                            down.consume()
                            drag(down.id) { change ->
                                moveHandle(handle, change.positionChange())
                                change.consume()
                            }
                        }
                    }
                    return@pointerInput
                }
                detectDragGestures(
                    onDragStart = { offset ->
                        if (nodes.size < 4) {
                            draggingIndex = -1
                            return@detectDragGestures
                        }
                        val handles = buildList {
                            for (i in 0 until 4) add(toCanvas(nodes[i], imageRect))
                            for (e in 0 until 4) {
                                val a = toCanvas(nodes[e], imageRect)
                                val b = toCanvas(nodes[(e + 1) % 4], imageRect)
                                add(Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f))
                            }
                        }
                        val best = handles.indices.minByOrNull { i ->
                            hypot(handles[i].x - offset.x, handles[i].y - offset.y)
                        } ?: -1
                        draggingIndex = if (
                            best >= 0 &&
                            hypot(handles[best].x - offset.x, handles[best].y - offset.y) <= touch * 1.6f
                        ) {
                            best
                        } else {
                            -1
                        }
                    },
                    onDragEnd = { draggingIndex = -1 },
                    onDragCancel = { draggingIndex = -1 },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        moveHandle(draggingIndex, dragAmount)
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

        // Edge midpoint handles (smaller, drawn beneath corner handles).
        val midR = midNodeRadius.toPx()
        for (e in 0 until 4) {
            val a = canvasQuad[e]
            val b = canvasQuad[(e + 1) % 4]
            val mid = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = midR + 1.5.dp.toPx(),
                center = mid
            )
            drawCircle(
                color = nodeColor,
                radius = midR,
                center = mid
            )
            if (4 + e == draggingIndex) {
                drawCircle(
                    color = Color.White,
                    radius = midR + 3.dp.toPx(),
                    center = mid,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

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

