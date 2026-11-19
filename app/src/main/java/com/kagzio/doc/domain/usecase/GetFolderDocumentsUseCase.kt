package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.repository.DocumentRepository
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
