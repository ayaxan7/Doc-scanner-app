package com.chirag.kagzio.domain.usecase

import com.chirag.kagzio.core.result.AppResult
import com.chirag.kagzio.core.result.resultOf
import com.chirag.kagzio.domain.model.DocumentAnalysis
import com.chirag.kagzio.domain.model.DocumentDetail
import com.chirag.kagzio.domain.model.ExportedFile
import com.chirag.kagzio.domain.model.ExportTarget
import com.chirag.kagzio.domain.repository.DocumentExporter
import javax.inject.Inject

/** Renders one document to a PDF in [target]. */
class ExportDocumentPdfUseCase @Inject constructor(
    private val documentExporter: DocumentExporter,
) {

    suspend operator fun invoke(
        document: DocumentDetail,
        analysis: DocumentAnalysis?,
        target: ExportTarget,
    ): AppResult<ExportedFile> = resultOf {
        require(document.pagePaths.isNotEmpty()) { "Cannot export a document without pages" }
        documentExporter.exportPdf(
            title = document.title,
            createdAt = document.createdAt,
            pagePaths = document.pagePaths,
            analysis = analysis,
            target = target,
        )
    }
}
