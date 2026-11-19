package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.repository.DocumentRepository
import javax.inject.Inject
import kotlinx.coroutines.withContext

class SearchDocumentsUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
    private val dispatchers: AppDispatchers,
) {
    /** Case-insensitive title search; blank queries return no results. */
    suspend operator fun invoke(query: String): AppResult<List<Document>> =
        withContext(dispatchers.io) {
            resultOf { documentRepository.searchDocuments(query) }
        }
}
