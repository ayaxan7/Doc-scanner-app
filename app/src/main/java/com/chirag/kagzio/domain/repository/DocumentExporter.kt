package com.chirag.kagzio.domain.repository

import com.chirag.kagzio.domain.model.DocumentAnalysis
import com.chirag.kagzio.domain.model.ExportedFile
import com.chirag.kagzio.domain.model.ExportTarget

/** Renders a scanned document plus its analysis into a PDF. */
interface DocumentExporter {

    suspend fun exportPdf(
        title: String,
        createdAt: Long,
        pagePaths: List<String>,
        analysis: DocumentAnalysis?,
        target: ExportTarget,
    ): ExportedFile
}
