package com.chirag.scanapp.domain.repository

import com.chirag.scanapp.domain.model.DocumentAnalysis
import com.chirag.scanapp.domain.model.ExportedFile
import com.chirag.scanapp.domain.model.ExportTarget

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
