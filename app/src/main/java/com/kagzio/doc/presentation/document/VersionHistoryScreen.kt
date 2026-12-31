package com.kagzio.doc.presentation.document

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.kagzio.doc.data.file.DocumentVersion
import com.kagzio.doc.presentation.aitools.AiToolTopBar
import com.kagzio.doc.presentation.theme.BackgroundLight
import com.kagzio.doc.presentation.theme.CardBackgroundLight
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.SecondaryColor
import com.kagzio.doc.presentation.theme.TagBlueBg
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray
import java.io.File
import java.text.DateFormat
import java.util.Date

val LocalVersionHistory = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun VersionHistoryScreen(
    versions: List<DocumentVersion>,
    onClose: () -> Unit,
    onEdit: (String) -> Unit,
    onExport: (DocumentVersion, com.kagzio.doc.domain.model.ExportTarget) -> Unit,
    onHelp: () -> Unit,
) {
    var selected by remember { mutableStateOf<DocumentVersion?>(null) }
    var restoring by remember { mutableStateOf(false) }
    val back = { if (!restoring) { if (selected != null) selected = null else onClose() } }

    Dialog(
        onDismissRequest = back,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = BackgroundLight,
        ) {
            val preview = selected
            if (preview != null) {
                var csvText by remember(preview.id) { mutableStateOf<String?>(null) }
                var previewError by remember(preview.id) { mutableStateOf<String?>(null) }
                val type = com.kagzio.doc.domain.model.DocumentType.fromStoredValue(preview.document.documentType)
                LaunchedEffect(preview.id) {
                    if (type == com.kagzio.doc.domain.model.DocumentType.CSV) {
                        runCatching {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                File(requireNotNull(preview.document.sourcePath)).readText()
                            }
                        }.onSuccess { csvText = it }.onFailure { previewError = "This version could not be opened." }
                    }
                }
                key(preview.id) {
                    var openSummary by remember { mutableStateOf(false) }
                    DocumentScreen(
                        uiState = DocumentUiState(
                            documentId = preview.document.id,
                            title = preview.document.title,
                            pagePaths = preview.document.pagePaths,
                            documentType = type,
                            sourcePath = preview.document.sourcePath,
                            thumbnailPath = preview.document.thumbnailPath,
                            summary = preview.document.summary.orEmpty(),
                            keyPoints = preview.document.keyPoints.orEmpty(),
                            hashtags = preview.document.hashtags.orEmpty(),
                            csvText = csvText,
                            isPreparing = type == com.kagzio.doc.domain.model.DocumentType.CSV && csvText == null && previewError == null,
                            isAnalysing = false,
                            analysisError = previewError?.let { com.kagzio.doc.core.ui.UiText.Literal(it) },
                        ),
                        onBack = back,
                        onRetry = { selected = null },
                        onToolClick = {},
                        previewMode = true,
                        openSummary = openSummary,
                        onSummarize = { openSummary = true },
                        onEnterEditMode = { if (!restoring) { restoring = true; onEdit(preview.id) } },
                        onDownload = { onExport(preview, com.kagzio.doc.domain.model.ExportTarget.Downloads) },
                        onShare = { onExport(preview, com.kagzio.doc.domain.model.ExportTarget.Share) },
                        onHelpClick = { onHelp() },
                    )
                }
            } else {
                val docTitle = versions.firstOrNull()?.document?.title?.ifBlank { "Document" } ?: "Document"
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BackgroundLight)
                        .navigationBarsPadding(),
                ) {
                    AiToolTopBar(
                        title = "Version history",
                        onBack = back,
                        onHelpClick = onHelp,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CardBackgroundLight)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = docTitle,
                            color = TextDark,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${versions.size} saved ${if (versions.size == 1) "version" else "versions"}",
                            color = TextGray,
                            fontSize = 12.5.sp,
                        )
                    }
                    HorizontalDivider(color = Color(0xFFE5E7EB))
                    if (versions.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No saved versions yet.",
                                color = TextGray,
                                fontSize = 14.sp,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            itemsIndexed(versions, key = { _, version -> version.id }) { index, version ->
                                VersionHistoryCard(
                                    version = version,
                                    isCurrent = index == 0,
                                    onClick = { if (!restoring) selected = version },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionHistoryCard(
    version: DocumentVersion,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    val pages = version.document.pageCount
    val previewFile = File(version.document.pagePaths.firstOrNull() ?: version.document.thumbnailPath.orEmpty())
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(
            width = 1.dp,
            color = if (isCurrent) PrimaryBlue.copy(alpha = 0.35f) else Color(0xFFE5E7EB),
        ),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                modifier = Modifier.size(width = 64.dp, height = 84.dp),
                shape = RoundedCornerShape(10.dp),
                color = CardBackgroundLight,
                border = BorderStroke(1.dp, SecondaryColor),
            ) {
                AsyncImage(
                    model = previewFile,
                    contentDescription = "Version preview",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isCurrent) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = TagBlueBg,
                        ) {
                            Text(
                                text = "Current",
                                color = PrimaryBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = "$pages ${if (pages == 1) "page" else "pages"}",
                        color = TextGray,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                        .format(Date(version.timestamp)),
                    color = TextDark,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tap to preview or restore",
                    color = TextGray,
                    fontSize = 11.5.sp,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open version",
                tint = TextGray,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
