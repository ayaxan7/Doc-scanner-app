package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.repository.DocumentRepository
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
