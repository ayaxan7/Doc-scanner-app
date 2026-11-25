package com.kagzio.doc.presentation.document.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.presentation.theme.PrimaryBlue
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

val defaultAnalysingMessages = listOf(
    "Analyzing your document. Please wait...",
    "Extracting key details & summary...",
    "Generating title & insights...",
    "Almost ready, please wait...",
)

@Composable
fun AnalysingScreen(
    modifier: Modifier = Modifier,
    messages: List<String> = defaultAnalysingMessages,
    switchIntervalMs: Long = 2000L,
) {
    var messageIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(messages, switchIntervalMs) {
        if (messages.size > 1) {
            while (true) {
                delay(switchIntervalMs.milliseconds)
                messageIndex = (messageIndex + 1) % messages.size
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = PrimaryBlue,
                trackColor = Color(0xFFE2E8F0),
            )

            Spacer(modifier = Modifier.height(24.dp))

            Crossfade(
                targetState = messageIndex,
                animationSpec = tween(durationMillis = 400),
                label = "analysingMessageCrossfade",
            ) { index ->
                Text(
                    text = messages.getOrElse(index) { messages.first() },
                    color = PrimaryBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                )
            }
        }
    }
}
