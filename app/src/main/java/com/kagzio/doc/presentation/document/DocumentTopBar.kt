package com.kagzio.doc.presentation.document

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.R
import com.kagzio.doc.presentation.document.components.AnalysingScreen
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TextGray

@Composable
fun DocumentTopBar(
    title: String,
    onBack: () -> Unit,
    onSave: () -> Unit,
    onDownload: () -> Unit,
    isExporting: Boolean = false,
    showEditIcon: Boolean = false,
    onEditClick: () -> Unit = {},
    onSummarizeClick: (() -> Unit)? = null,
    onHelpClick: (() -> Unit)? = null,
    showSaveIcon: Boolean = false,
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PrimaryBlue)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
//        Spacer(modifier = Modifier.width(2.dp))
        Text(
            text = title.ifBlank { "Scanned document" },
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            modifier = Modifier.weight(1f),
            overflow = TextOverflow.Ellipsis
        )
        if (onSummarizeClick != null) {
            if (showEditIcon) {
                TopBarAction(painterResource(R.drawable.ic_edit_doc), "Edit", onEditClick, false)
            }

            TopBarAction(
                painterResource(R.drawable.ic_summarise_doc),
                "Summary",
                onClick = onSummarizeClick,
                isLoading = false
            )

        } else if (showEditIcon) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onEditClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit_doc),
                    contentDescription = "Edit document",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

//        TopBarAction(
//            painter = painterResource(R.drawable.ic_save),
//            contentDescription = "Save",
//            onClick = onSave,
//            isLoading = isExporting,
//        )
//        Spacer(modifier = Modifier.width(4.dp))
//        TopBarAction(
//            painter = painterResource(R.drawable.ic_download),
//            contentDescription = "Download",
//            onClick = onDownload,
//            isLoading = isExporting,
//        )
        if (showSaveIcon) {
//            LocalVersionHistory.current?.let { openHistory ->
//                androidx.compose.material3.Button(onClick = openHistory) {
//                    Icon("History", color = Color.White)
//                }
//            }
            LocalVersionHistory.current?.let { openHistory ->
                TopBarAction(
                    painterResource(R.drawable.ic_version_history),
                    contentDescription = "Version History",
                    onClick = openHistory,
                    isLoading = false
                )
            }
            TopBarAction(
                painterResource(R.drawable.ic_save),
                "Save",
                onClick = onSave,
                isLoading = false,
            )
        }
        if (onHelpClick != null) {
            TopBarAction(
                painterResource(R.drawable.ic_profile_help),
                "Guide",
                onClick = onHelpClick,
                isLoading = false,
            )
        }
    }
}

@Composable
fun TopBarAction(
    painter: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    isLoading: Boolean,
) {
    Box(
        modifier = Modifier
            .wrapContentSize()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painter,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
//                Text(
//                    text = contentDescription,
//                    color = Color.White,
//                    fontSize = 10.sp,
//                    fontWeight = FontWeight.Normal,
//                    lineHeight = 12.sp
//                )
            }
        }
    }
    Spacer(modifier = Modifier.width(12.dp))
}

@Composable
fun AnalysingBody() {
    AnalysingScreen()
}

@Composable
fun AnalysisFailedBody(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message.ifBlank { "We could not analyse this document" },
            color = TextGray,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Try again",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .clip(RoundedCornerShape(50.dp))
                .background(PrimaryBlue)
                .clickable(onClick = onRetry)
                .padding(horizontal = 24.dp, vertical = 10.dp),
        )
    }
}
