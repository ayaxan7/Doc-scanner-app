package com.chirag.kagzio.domain.usecase

import com.chirag.kagzio.core.dispatchers.AppDispatchers
import com.chirag.kagzio.core.result.AppResult
import com.chirag.kagzio.core.result.resultOf
import com.chirag.kagzio.domain.model.Document
import com.chirag.kagzio.domain.repository.DocumentRepository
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
