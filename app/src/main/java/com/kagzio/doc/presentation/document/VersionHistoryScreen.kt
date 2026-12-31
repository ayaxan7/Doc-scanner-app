package com.kagzio.doc.presentation.document

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.kagzio.doc.data.file.DocumentVersion
import java.io.File
import java.text.DateFormat
import java.util.Date

val LocalVersionHistory = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun VersionHistoryScreen(versions: List<DocumentVersion>, onClose: () -> Unit, onEdit: (String) -> Unit,
    onExport: (DocumentVersion, com.kagzio.doc.domain.model.ExportTarget) -> Unit,
    onHelp: () -> Unit,
) {
    var selected by remember { mutableStateOf<DocumentVersion?>(null) }
    var restoring by remember { mutableStateOf(false) }
    val back = { if (!restoring) { if (selected != null) selected = null else onClose() } }
    Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            val preview = selected
            if (preview != null) {
                var csvText by remember(preview.id) { mutableStateOf<String?>(null) }
                var previewError by remember(preview.id) { mutableStateOf<String?>(null) }
                val type = com.kagzio.doc.domain.model.DocumentType.fromStoredValue(preview.document.documentType)
                LaunchedEffect(preview.id) {
                    if (type == com.kagzio.doc.domain.model.DocumentType.CSV) {
                        runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            File(requireNotNull(preview.document.sourcePath)).readText()
                        } }.onSuccess { csvText = it }.onFailure { previewError = "This version could not be opened." }
                    }
                }
                key(preview.id) {
                    var openSummary by remember { mutableStateOf(false) }
                    DocumentScreen(
                        uiState = DocumentUiState(
                            documentId = preview.document.id, title = preview.document.title,
                            pagePaths = preview.document.pagePaths, documentType = type,
                            sourcePath = preview.document.sourcePath, thumbnailPath = preview.document.thumbnailPath,
                            summary = preview.document.summary.orEmpty(), keyPoints = preview.document.keyPoints.orEmpty(),
                            hashtags = preview.document.hashtags.orEmpty(), csvText = csvText,
                            isPreparing = type == com.kagzio.doc.domain.model.DocumentType.CSV && csvText == null && previewError == null,
                            isAnalysing = false,
                            analysisError = previewError?.let { com.kagzio.doc.core.ui.UiText.Literal(it) },
                        ),
                        onBack = back, onRetry = { selected = null }, onToolClick = {},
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
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    TextButton(onClick = back, enabled = !restoring) { Text("Back") }
                    Text("Version history",
                        modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.titleLarge)
                }
                Text(selected?.document?.title ?: versions.firstOrNull()?.document?.title.orEmpty(),
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(12.dp))
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(versions, key = { _, version -> version.id }) { index, version ->
                            OutlinedCard(Modifier.fillMaxWidth().clickable { selected = version }) {
                                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    AsyncImage(File(version.document.pagePaths.firstOrNull()
                                        ?: version.document.thumbnailPath.orEmpty()), "Version preview",
                                        modifier = Modifier.size(72.dp, 92.dp), contentScale = ContentScale.Fit)
                                    Column {
                                        Text(DateFormat.getDateTimeInstance().format(Date(version.timestamp)))
                                        Text("${version.document.pageCount} pages")
                                        if (index == 0) Text("Current", color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
            }
            }
        }
    }
}
