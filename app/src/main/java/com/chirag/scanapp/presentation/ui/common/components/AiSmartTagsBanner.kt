package com.chirag.scanapp.presentation.ui.common.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chirag.scanapp.R
import com.chirag.scanapp.presentation.ui.theme.PrimaryBlue

@Composable
fun AiSmartTagsBanner(
    modifier: Modifier = Modifier,
    onScanNowClick: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable{
                onScanNowClick()
            }
    ) {

        Image(
            painter = painterResource(
                id = R.drawable.ai_homescreen_banner_bg
            ),
            contentDescription = "AI Smart Powered Tags",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.matchParentSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 14.dp,
                    bottom = 12.dp
                )
        ) {

            // -----------------------------------------------------
            // NEW FEATURE
            // -----------------------------------------------------

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {

                Image(
                    painter = painterResource(
                        id = R.drawable.ic_ai
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )

                Text(
                    text = "NEW FEATURE",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp
                )
            }

//            Spacer(
//                modifier = Modifier.height(10.dp)
//            )

            // -----------------------------------------------------
            // TITLE
            // -----------------------------------------------------

            Text(
                text = "AI-Powered Smart Tags",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 25.sp
            )

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            Text(
                text = "Automatically categorize your scans with intelligent metadata.",
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                lineHeight = 12.sp
            )
            Spacer(
                modifier = Modifier.height(8.dp)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(
                        PrimaryBlue
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(50.dp)
                    )
                    .clickable {
                        // TODO: Trigger scan
                    }
                    .padding(
                        horizontal = 12.dp,
                        vertical = 2.dp
                    )
            ) {

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {

                    Icon(
                        painter = painterResource(
                            id = R.drawable.ic_scan
                        ),
                        contentDescription = "Scan Now",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )

                    Text(
                        text = "Scan Now",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}