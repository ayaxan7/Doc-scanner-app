package com.kagzio.doc.domain.repository

import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.model.Folder
import kotlinx.coroutines.flow.Flow

/** Manages content-based folders and document-to-folder assignments. */
interface FolderRepository {

    /** Observes all folders, newest/most-relevant first. */
    fun observeFolders(): Flow<List<Folder>>

    /** Returns all folders. */
    suspend fun getAllFolders(): List<Folder>

    /** Returns a single folder by id, or null when it does not exist. */
    suspend fun getFolder(id: String): Folder?

    /** Persists a folder, replacing any folder with the same id. Returns the folder id. */
    suspend fun saveFolder(folder: Folder): String

    /** Deletes a folder by id. Documents assigned to it keep their folder_id. Returns rows affected. */
    suspend fun deleteFolder(id: String): Int

    /** Assigns a document to a folder. Pass null to uncategorize. Returns rows affected. */
    suspend fun assignDocumentToFolder(documentId: Long, folderId: String?): Int

    /** Returns all documents assigned to the given folder id. */
    suspend fun getDocumentsInFolder(folderId: String): List<Document>

    /** Ensures the predefined seed categories exist as folders. Safe to call repeatedly. */
    suspend fun ensureSeedFoldersExist()

    /** Records the current time as the folder's last-updated timestamp in the database. */
    suspend fun touchFolderTimestamp(folderId: String, timestamp: Long)

    /** Deletes any seed folders that do not contain any documents. */
    suspend fun deleteEmptySeedFolders()
}
