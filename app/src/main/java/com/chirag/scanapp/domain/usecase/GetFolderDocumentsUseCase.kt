package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.repository.DocumentRepository
import javax.inject.Inject
import kotlinx.coroutines.withContext

/** All documents assigned to the folder identified by [folderId]. */
class GetFolderDocumentsUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
    private val dispatchers: AppDispatchers,
) {
    suspend operator fun invoke(folderId: String): AppResult<List<Document>> =
        withContext(dispatchers.io) {
            resultOf {
                documentRepository.getAllDocuments()
                    .filter { it.folderId == folderId }
            }
        }
}
