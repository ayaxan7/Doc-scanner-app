package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.repository.DocumentRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn

class ObserveDocumentsUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
    private val dispatchers: AppDispatchers,
) {
    /** Newest-first stream of stored documents, mapped off the main thread. */
    operator fun invoke(): Flow<List<Document>> =
        documentRepository.observeDocuments().flowOn(dispatchers.io)
}
