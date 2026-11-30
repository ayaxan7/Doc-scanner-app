package com.kagzio.doc.presentation.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.core.util.DocumentFormatters
import com.kagzio.doc.domain.model.TrashDocument
import com.kagzio.doc.domain.repository.TrashRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TrashItemUiModel(
    val id: Long,
    val title: String,
    val subtitle: String,
    val tag: String?,
    val thumbnailPath: String?,
)

data class TrashUiState(
    val documents: List<TrashItemUiModel> = emptyList(),
    val documentToRestore: TrashItemUiModel? = null,
    val documentToDeletePermanently: TrashItemUiModel? = null,
    val isLoading: Boolean = false,
)

@HiltViewModel
class TrashViewModel @Inject constructor(
    private val trashRepository: TrashRepository,
) : ViewModel() {

    private val _documentToRestore = MutableStateFlow<TrashItemUiModel?>(null)
    private val _documentToDeletePermanently = MutableStateFlow<TrashItemUiModel?>(null)

    val uiState: StateFlow<TrashUiState> = combine(
        trashRepository.observeTrashedDocuments(),
        _documentToRestore,
        _documentToDeletePermanently,
    ) { docs, toRestore, toDelete ->
        TrashUiState(
            documents = docs.map { it.toUiModel() },
            documentToRestore = toRestore,
            documentToDeletePermanently = toDelete,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = TrashUiState(isLoading = true),
    )

    fun onRestoreClicked(item: TrashItemUiModel) {
        _documentToRestore.value = item
    }

    fun dismissRestoreDialog() {
        _documentToRestore.value = null
    }

    fun confirmRestore() {
        val item = _documentToRestore.value ?: return
        viewModelScope.launch {
            trashRepository.restoreDocument(item.id)
            _documentToRestore.value = null
        }
    }

    fun onDeletePermanentlyClicked(item: TrashItemUiModel) {
        _documentToDeletePermanently.value = item
    }

    fun dismissDeletePermanentlyDialog() {
        _documentToDeletePermanently.value = null
    }

    fun confirmDeletePermanently() {
        val item = _documentToDeletePermanently.value ?: return
        viewModelScope.launch {
            trashRepository.permanentlyDeleteDocument(item.id)
            _documentToDeletePermanently.value = null
        }
    }

    private fun TrashDocument.toUiModel(): TrashItemUiModel {
        val dateStr = DocumentFormatters.formatDate(deletedAt)
        val sizeStr = DocumentFormatters.formatSize(totalSizeBytes)
        val tagStr = hashtags.firstOrNull()?.removePrefix("#") ?: "Doc"
        return TrashItemUiModel(
            id = id,
            title = title,
            subtitle = "$dateStr • $sizeStr",
            tag = tagStr,
            thumbnailPath = thumbnailPath,
        )
    }
}
