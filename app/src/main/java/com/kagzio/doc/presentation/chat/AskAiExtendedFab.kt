package com.kagzio.doc.presentation.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kagzio.doc.R
import com.kagzio.doc.presentation.theme.PrimaryBlue
import kotlinx.coroutines.delay

/**
 * Tracks screen pointer interactions and returns whether the Ask AI FAB should
 * currently be visible (visible on entry and on any touch/scroll, hiding after 1s of inactivity).
 */
@Composable
fun rememberAskAiFabVisibility(): Pair<Boolean, Modifier> {
    var interactionTick by remember { mutableIntStateOf(0) }
    var visible by remember { mutableStateOf(true) }

    LaunchedEffect(interactionTick) {
        visible = true
        delay(1_000L)
        visible = false
    }

    val detectorModifier = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                interactionTick++
            }
        }
    }
    return visible to detectorModifier
}

@Composable
fun AskAiExtendedFab(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
        exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
    ) {
        ExtendedFloatingActionButton(
            onClick = onClick,
            containerColor = PrimaryBlue,
            contentColor = Color.White,
            icon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_ai_chat),
                    contentDescription = "Ask AI",
                    modifier = Modifier.size(22.dp),
                )
            },
            text = {
                Text(
                    text = "Ask AI",
                    fontWeight = FontWeight.SemiBold,
                )
            },
        )
    }
}
