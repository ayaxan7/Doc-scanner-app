package com.kagzio.doc.presentation.common.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.R
import com.kagzio.doc.presentation.theme.GradientBlueStart
import com.kagzio.doc.presentation.theme.GradientPurpleEnd

private fun tightStyle(
    fontSize: Int,
    fontWeight: FontWeight = FontWeight.Normal,
    color: Color = Color.Unspecified,
): TextStyle = TextStyle(
    fontSize = fontSize.sp,
    lineHeight = fontSize.sp,
    fontWeight = fontWeight,
    color = color,
)

/**
 * Reusable banner card encouraging users to invite friends and share the app.
 * Can be embedded in Profile, About App, or any other destination.
 */
@Composable
fun InviteAndShareCard(
    modifier: Modifier = Modifier,
    title: String = "Invite & Share",
    description: String = "Share it with your friends and simplify their document life",
    buttonText: String = "Share Now",
    gradientColors: List<Color> = listOf(GradientBlueStart, GradientPurpleEnd),
    onShareNow: () -> Unit = {},
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(gradientColors),
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(16.dp),
        ) {
            // Watermark decoration in background
            Icon(
                painter = painterResource(id = R.drawable.ic_profile_share_now),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.15f),
                modifier = Modifier
                    .size(90.dp)
                    .align(Alignment.BottomEnd),
            )

            Column(
                modifier = Modifier.fillMaxWidth(0.85f),
            ) {
                Text(
                    text = title,
                    style = tightStyle(16, FontWeight.Bold, Color.White),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = description,
                    style = tightStyle(12, FontWeight.Normal, Color.White.copy(alpha = 0.85f)),
                )
                Spacer(modifier = Modifier.height(12.dp))

                // "Share Now" pill button
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0xFF0F399B).copy(alpha = 0.7f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable(onClick = onShareNow)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_profile_share_now),
                        contentDescription = buttonText,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = buttonText,
                        style = tightStyle(11, FontWeight.SemiBold, Color.White),
                    )
                }
            }
        }
    }
}
