package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.repository.DocumentRepository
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
