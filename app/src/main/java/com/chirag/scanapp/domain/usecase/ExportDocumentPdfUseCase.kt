package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.resultOf
import com.chirag.scanapp.domain.model.DocumentAnalysis
import com.chirag.scanapp.domain.model.DocumentDetail
import com.chirag.scanapp.domain.model.ExportedFile
import com.chirag.scanapp.domain.model.ExportTarget
import com.chirag.scanapp.domain.repository.DocumentExporter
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
