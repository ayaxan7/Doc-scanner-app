package com.chirag.scanapp.presentation.ui.screens.homescreen

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.data.DocumentItem
import com.chirag.scanapp.data.local.DocumentEntity
import com.chirag.scanapp.data.repository.DocumentRepository
import com.chirag.scanapp.presentation.ui.theme.TagBlueBg
import com.chirag.scanapp.presentation.ui.theme.TagBlueText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DocumentRepository(application)

    val scannedDocs: StateFlow<List<DocumentItem>> = repository.documents
        .map { docs -> docs.map { it.toDocumentItem() } }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun DocumentEntity.toDocumentItem(): DocumentItem {
        val totalBytes = pagePaths.sumOf { path -> File(path).length() }
        return DocumentItem(
            id = id.toString(),
            title = title,
            date = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault())
                .format(Date(createdAt)),
            size = formatSize(totalBytes),
            tag = "$pageCount ${if (pageCount == 1) "page" else "pages"}",
            tagColor = TagBlueText,
            tagBg = TagBlueBg
        )
    }

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
        bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
        else -> "$bytes B"
    }
}
