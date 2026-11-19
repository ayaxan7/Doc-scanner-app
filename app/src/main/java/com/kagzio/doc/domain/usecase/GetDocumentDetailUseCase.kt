package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.repository.DocumentRepository
import javax.inject.Inject

/** Loads a document with its pages and persisted analysis. */
class GetDocumentDetailUseCase @Inject constructor(
    private val documentRepository: DocumentRepository,
) {

    suspend operator fun invoke(documentId: Long): AppResult<DocumentDetail> = resultOf {
        documentRepository.getDocumentDetail(documentId)
            ?: error("Document $documentId was not found")
    }
}
