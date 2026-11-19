package com.chirag.kagzio.domain.usecase

import com.chirag.kagzio.core.dispatchers.AppDispatchers
import com.chirag.kagzio.core.result.AppResult
import com.chirag.kagzio.core.result.resultOf
import com.chirag.kagzio.domain.model.Document
import com.chirag.kagzio.domain.repository.DocumentRepository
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
