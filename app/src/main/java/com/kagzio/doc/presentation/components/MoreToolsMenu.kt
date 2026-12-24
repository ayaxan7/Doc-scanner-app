package com.kagzio.doc.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Surface
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kagzio.doc.presentation.theme.PrimaryBlue

val ToolActionShape = RoundedCornerShape(12.dp)
val ToolActionHeight = 54.dp

private val tools = listOf(
    "compress" to "Compress",
    "merge" to "Merge",
    "convert" to "Convert",
    "split" to "Split",
    "summary" to "AI Summary",
)

@Composable
fun MoreToolsMenu(
    currentTool: String,
    onToolSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    outputFilePath: String? = null,
    supportedOutputCounts: Map<String, Int>? = null,
    totalOutputs: Int = 1,
) {
    var expanded by remember { mutableStateOf(false) }
    val available = remember(currentTool, outputFilePath, supportedOutputCounts) {
        val filtered = tools.filter { (id, _) ->
            id != currentTool && (supportedOutputCounts?.let { (it[id] ?: 0) > 0 }
                ?: (outputFilePath == null || com.kagzio.doc.data.file.FileFormatSupport.supportsTool(id, outputFilePath)))
        }
        if (supportedOutputCounts != null) filtered else filtered.ifEmpty { listOf("summary" to "AI Summary") }
    }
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
                val x = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.right - popupContentSize.width else anchorBounds.left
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
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
                        available.forEach { (id, label) ->
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = PrimaryBlue)
                                    val count = supportedOutputCounts?.get(id)
                                    if (count != null && count < totalOutputs) Text("  $count/$totalOutputs", color = Color.Gray, style = androidx.compose.material3.MaterialTheme.typography.labelSmall)
                                } },
                                onClick = { expanded = false; onToolSelected(id) },
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(ToolActionHeight)
                .background(Color.White, ToolActionShape)
                .border(1.dp, PrimaryBlue, ToolActionShape)
                .clickable { expanded = !expanded }
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("More tools", color = PrimaryBlue)
            Icon(
                imageVector = if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                contentDescription = if (expanded) "Hide more tools" else "Show more tools",
                tint = PrimaryBlue,
            )
        }
    }
}
