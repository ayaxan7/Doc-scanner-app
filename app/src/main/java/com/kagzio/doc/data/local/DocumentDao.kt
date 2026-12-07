package com.kagzio.doc.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.kagzio.doc.domain.model.DocumentType
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("UPDATE documents SET owner_user_id = :userId WHERE owner_user_id = ''")
    suspend fun adoptLegacyDocuments(userId: String)

    @Query("SELECT * FROM documents ORDER BY createdAt DESC")
    fun observeDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents ORDER BY createdAt DESC")
    suspend fun getAllDocuments(): List<DocumentEntity>

    @androidx.room.Upsert
    suspend fun upsert(document: DocumentEntity)

    @Query("UPDATE documents SET sync_revision=:revision, sync_fingerprint=:fingerprint WHERE sync_id=:syncId")
    suspend fun acknowledgeSync(syncId: String, revision: Long, fingerprint: String)

    @Query("UPDATE documents SET sync_id=:newId, sync_revision=0, sync_fingerprint=NULL WHERE sync_id=:oldId")
    suspend fun reassignSyncId(oldId: String, newId: String)

    @Query("SELECT * FROM documents WHERE id = :documentId")
    suspend fun getById(documentId: Long): DocumentEntity?

    @Query("SELECT * FROM documents WHERE title LIKE '%' || :query || '%' ORDER BY createdAt DESC")
    suspend fun searchDocuments(query: String): List<DocumentEntity>

    @Insert
    suspend fun insert(document: DocumentEntity): Long

    @Query(
        """
        DELETE FROM documents WHERE id = :documentId
        """,
    )
    suspend fun deleteDocumentById(documentId: Long): Int

    @Query(
        """
        UPDATE documents
        SET title = :title, summary = :summary, keyPoints = :keyPoints, hashtags = :hashtags
        WHERE id = :documentId
        """,
    )
    suspend fun updateAnalysis(
        documentId: Long,
        title: String,
        summary: String?,
        keyPoints: List<String>?,
        hashtags: List<String>?,
    ): Int

    @Query(
        """
        UPDATE documents
        SET title = :title, pageCount = :pageCount, pagePaths = :pagePaths,
            document_type = :documentType, source_path = :sourcePath
        WHERE id = :documentId
        """,
    )
    suspend fun updateDocument(
        documentId: Long,
        title: String,
        pageCount: Int,
        pagePaths: List<String>,
        documentType: Int = DocumentType.SCANNED.storedValue,
        sourcePath: String? = null,
    ): Int

    @Query(
        """
        UPDATE documents
        SET pdf_path = :pdfPath
        WHERE id = :documentId
        """
    )
    suspend fun updateDocumentPdf(documentId: Long, pdfPath: String): Int

    @Query(
        """
        UPDATE documents
        SET thumbnail_path = :thumbnailPath
        WHERE id = :documentId
        """
    )
    suspend fun updateDocumentThumbnail(documentId: Long, thumbnailPath: String?): Int

    @Query(
        """
        UPDATE documents
        SET folder_id = :folderId
        WHERE id = :documentId
        """
    )
    suspend fun updateFolderId(documentId: Long, folderId: String?): Int

    @Query("UPDATE documents SET is_favourite = :isFavourite WHERE id = :documentId")
    suspend fun setFavourite(documentId: Long, isFavourite: Boolean): Int

    @Query("SELECT * FROM documents WHERE is_favourite = 1 ORDER BY createdAt DESC")
    fun observeFavourites(): Flow<List<DocumentEntity>>
}
