package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.core.util.DocumentFormatters
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.repository.DocumentRepository
import javax.inject.Inject
import kotlinx.coroutines.withContext

class GetFolderDocumentsUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
    private val dispatchers: AppDispatchers,
) {
    /** All documents belonging to the month bucket identified by [folderId]. */
    suspend operator fun invoke(folderId: String): AppResult<List<Document>> =
        withContext(dispatchers.io) {
            resultOf {
                documentRepository.getAllDocuments()
                    .filter { DocumentFormatters.folderIdFor(it.createdAt) == folderId }
            }
        }
}
