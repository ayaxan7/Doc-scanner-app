package com.chirag.scanapp.presentation.document

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chirag.scanapp.R
import com.chirag.scanapp.presentation.theme.PrimaryBlue

enum class CropAspectRatio(val label: String) {
    AUTO_DETECT("Auto"), FREE("Free"), RATIO_1_1("1 : 1"), RATIO_4_5("4 : 5"), RATIO_9_16("9 : 16"), RATIO_4_3(
        "4 : 3"
    );
}

@Composable
fun CropAspectRatioBar(
    selectedRatio: CropAspectRatio, onRatioSelected: (CropAspectRatio) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CropAspectRatio.entries.forEach { option ->
            val isSelected = option == selectedRatio
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onRatioSelected(option) }
                    .padding(horizontal = 8.dp, vertical = 4.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelected) PrimaryBlue else Color(0xFFCFD8DC)),
                    contentAlignment = Alignment.Center
                ) {
                    when (option) {
                        CropAspectRatio.AUTO_DETECT -> {
                            Icon(
                                painter = painterResource(R.drawable.ic_crop_auto_detect),
                                contentDescription = option.label,
                                tint = if (isSelected) Color.White else Color.Unspecified,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        CropAspectRatio.FREE -> {
                            Icon(
                                painter = painterResource(R.drawable.ic_crop),
                                contentDescription = option.label,
                                tint = if (isSelected) Color.White else Color.Unspecified,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        else -> {
                            // Aspect ratio preview box icon
                            val (boxW, boxH) = when (option) {
                                CropAspectRatio.RATIO_1_1 -> Pair(18.dp, 18.dp)
                                CropAspectRatio.RATIO_4_5 -> Pair(16.dp, 20.dp)
                                CropAspectRatio.RATIO_9_16 -> Pair(12.dp, 22.dp)
                                CropAspectRatio.RATIO_4_3 -> Pair(22.dp, 16.dp)
                                else -> Pair(18.dp, 18.dp)
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = boxW, height = boxH)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isSelected) Color.White else Color(0xFFB0BEC5))
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = option.label,
                    color = Color(0xFF1E293B),
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    lineHeight = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
