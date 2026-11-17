package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.domain.repository.FolderRepository
import javax.inject.Inject

/** Ensures the predefined seed folder categories exist. Safe to call repeatedly. */
class EnsureSeedFoldersUseCase @Inject constructor(
    private val folderRepository: FolderRepository,
) {
    suspend operator fun invoke() {
        folderRepository.ensureSeedFoldersExist()
    }
}

/** Assigns a document to a folder. Pass null folderId to uncategorize. */
class AssignDocumentToFolderUseCase @Inject constructor(
    private val folderRepository: FolderRepository,
) {
    suspend operator fun invoke(documentId: Long, folderId: String?): Int =
        folderRepository.assignDocumentToFolder(documentId, folderId)
}
