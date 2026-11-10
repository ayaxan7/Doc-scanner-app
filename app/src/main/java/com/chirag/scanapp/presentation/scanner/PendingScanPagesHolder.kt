package com.chirag.scanapp.presentation.scanner

import com.chirag.scanapp.domain.model.DocumentType
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Holds state produced by the scan session (or an import) so the document screen can apply it
 * after navigating back from the scan graph / home upload:
 * - [paths]: the warped page paths to append / use as the initial document pages (empty for CSV).
 * - [appendToDocumentId]: the id of the document to append to (null when creating a new document).
 * - [documentType]: the kind of document being created (SCANNED by default).
 * - [sourcePath]: for non-image documents (CSV), the path of the stored source file.
 */
@Singleton
class PendingScanPagesHolder @Inject constructor() {
    private val _paths = MutableStateFlow<List<String>>(emptyList())
    val paths: MutableStateFlow<List<String>> = _paths

    private val _appendToDocumentId = MutableStateFlow<Long?>(null)
    val appendToDocumentId: MutableStateFlow<Long?> = _appendToDocumentId

    private val _documentType = MutableStateFlow(DocumentType.SCANNED)
    val documentType: MutableStateFlow<DocumentType> = _documentType

    private val _sourcePath = MutableStateFlow<String?>(null)
    val sourcePath: MutableStateFlow<String?> = _sourcePath

    fun set(
        paths: List<String>,
        appendToDocumentId: Long?,
        documentType: DocumentType = DocumentType.SCANNED,
        sourcePath: String? = null,
    ) {
        _paths.value = paths
        _appendToDocumentId.value = appendToDocumentId
        _documentType.value = documentType
        _sourcePath.value = sourcePath
    }

    fun clear() {
        _paths.value = emptyList()
        _appendToDocumentId.value = null
        _documentType.value = DocumentType.SCANNED
        _sourcePath.value = null
    }
}
