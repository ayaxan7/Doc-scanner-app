package com.chirag.kagzio.presentation.document

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chirag.kagzio.R
import com.chirag.kagzio.presentation.theme.PrimaryBlue

data class Tool(
    @DrawableRes val icon: Int, val label: String, val action: String
)

@Composable
fun ToolBar(
    onToolClick: (String) -> Unit,
    isCropping: Boolean = false,
    isRotating: Boolean = false,
    isFiltering: Boolean = false,
    onCropToggled: () -> Unit = {},
    onRotateToggled: () -> Unit = {},
    onFilterToggled: () -> Unit = {},
    onAddPage: () -> Unit = {},
    cropQuad: List<Offset> = emptyList(),
) {
    val tools = listOf(
        Tool(R.drawable.ic_upload, "Add", "add"),
        Tool(R.drawable.ic_crop, "Crop", "crop"),
        Tool(R.drawable.ic_rotate, "Rotate", "rotate"),
        Tool(R.drawable.ic_filter, "Filter", "filter"),
        Tool(R.drawable.ic_add_sign, "Add sign", "sign"),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PrimaryBlue)
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        tools.forEach { (icon, label, id) ->
            val isCrop = id == "crop"
            val isAdd = id == "add"
            val isRotate = id == "rotate"
            val isFilter = id == "filter"
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        onToolClick(id)
                        when {
                            isRotate -> onRotateToggled()
                            isCrop -> onCropToggled()
                            isFilter -> onFilterToggled()
                            isAdd -> onAddPage()
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = if ((isCrop && isCropping) || (isRotate && isRotating) || (isFilter && isFiltering)) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
