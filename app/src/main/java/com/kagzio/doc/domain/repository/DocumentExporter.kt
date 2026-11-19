package com.kagzio.doc.domain.repository

import com.kagzio.doc.domain.model.DocumentAnalysis
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.ExportTarget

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
