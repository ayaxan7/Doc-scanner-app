package com.chirag.scanapp.presentation.scanner

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Holds state produced by the scan session so the document screen can apply it after navigating
 * back from the scan graph:
 * - [paths]: the warped page paths to append / use as the initial document pages.
 * - [appendToDocumentId]: the id of the document to append to (null when creating a new document).
 */
@Singleton
class PendingScanPagesHolder @Inject constructor() {
    private val _paths = MutableStateFlow<List<String>>(emptyList())
    val paths: MutableStateFlow<List<String>> = _paths

    private val _appendToDocumentId = MutableStateFlow<Long?>(null)
    val appendToDocumentId: MutableStateFlow<Long?> = _appendToDocumentId

    fun set(paths: List<String>, appendToDocumentId: Long?) {
        _paths.value = paths
        _appendToDocumentId.value = appendToDocumentId
    }

    fun clear() {
        _paths.value = emptyList()
        _appendToDocumentId.value = null
    }
}
