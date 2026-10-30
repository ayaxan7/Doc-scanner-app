package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.domain.model.DocumentDetail
import com.chirag.scanapp.domain.repository.DocumentRepository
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
