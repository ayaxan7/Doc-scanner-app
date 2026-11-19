package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.domain.model.DocumentAnalysis
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.repository.DocumentExporter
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
