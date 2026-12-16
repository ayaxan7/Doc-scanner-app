package com.kagzio.doc.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
) {
    var expanded by remember { mutableStateOf(false) }
    val available = remember(currentTool, outputFilePath) {
        val filtered = tools.filter { (id, _) ->
            id != currentTool && (outputFilePath == null || com.kagzio.doc.data.file.FileFormatSupport.supportsTool(id, outputFilePath))
        }
        filtered.ifEmpty { listOf("summary" to "AI Summary") }
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            available.forEach { (id, label) ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(label, color = PrimaryBlue) },
                    onClick = { expanded = false; onToolSelected(id) },
                )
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
