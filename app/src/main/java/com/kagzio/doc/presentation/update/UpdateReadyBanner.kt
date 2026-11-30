package com.kagzio.doc.presentation.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.presentation.theme.PrimaryBlue

/**
 * Persistent, non-blocking banner shown once a flexible update has been downloaded.
 * Stays visible until the user taps "Restart now", which triggers install + app restart.
 */
@Composable
fun UpdateReadyBanner(
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Update ready!",
            style = TextStyle(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        Text(
            text = "A new version has been downloaded. Restart the app to install the latest update.",
            style = TextStyle(
                fontSize = 13.sp,
            ),
        )
        Button(
            onClick = onRestart,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
        ) {
            Text(text = "Restart now")
        }
    }
}
