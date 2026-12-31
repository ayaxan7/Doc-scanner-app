package com.kagzio.doc.domain.repository

import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.model.DocumentAnalysis
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.model.DocumentStats
import com.kagzio.doc.domain.model.DocumentType
import kotlinx.coroutines.flow.Flow

interface DocumentRepository {
    suspend fun getVersions(documentId: Long): List<com.kagzio.doc.data.file.DocumentVersion> = emptyList()
    suspend fun checkpointVersions(documentId: Long): List<com.kagzio.doc.data.file.DocumentVersion> = emptyList()
    suspend fun restoreVersion(documentId: Long, versionId: String) {}

    fun observeDocuments(): Flow<List<Document>>

    suspend fun getAllDocuments(): List<Document>

    suspend fun searchDocuments(query: String): List<Document>

    suspend fun getDocumentStats(): DocumentStats

    suspend fun saveDocument(
        title: String,
        createdAt: Long,
        pagePaths: List<String>,
        documentType: Int = DocumentType.SCANNED.storedValue,
        sourcePath: String? = null,
        thumbnailPath: String? = null,
    ): Long

    /** Pages plus any persisted analysis, or null when [documentId] is unknown. */
    suspend fun getDocumentDetail(documentId: Long): DocumentDetail?

    /** Stores the AI title/summary/points. A null [analysis] clears them. */
    suspend fun updateAnalysis(documentId: Long, analysis: DocumentAnalysis?)

    /** Persists the current page list (e.g. after a crop) to Room / app storage. */
    suspend fun updateDocument(
        documentId: Long,
        title: String,
        pageCount: Int,
        pagePaths: List<String>,
        documentType: Int = DocumentType.SCANNED.storedValue,
        sourcePath: String? = null,
    ): Int

    /** Stores the path of a saved PDF rendition for a document. */
    suspend fun updateDocumentPdf(documentId: Long, pdfPath: String): Int

    /** Stores the path of a rendered thumbnail for CSV/XLSX documents. */
    suspend fun updateDocumentThumbnail(documentId: Long, thumbnailPath: String?): Int

    /** Assigns a document to a folder. Pass null to uncategorize. Returns rows affected. */
    suspend fun updateFolderId(documentId: Long, folderId: String?): Int

    /** Removes a document record (and its page image files, plus its source file) from app storage. */
    suspend fun deleteDocument(documentId: Long) {}

    /** Toggles the favourite flag for a document. */
    suspend fun setFavourite(documentId: Long, isFavourite: Boolean) {}

    /** Observes the list of favourite documents, emitting on every change. */
    fun observeFavouriteDocuments(): Flow<List<Document>> = kotlinx.coroutines.flow.flowOf(emptyList())
}
