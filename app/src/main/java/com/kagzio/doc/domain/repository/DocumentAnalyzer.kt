package com.kagzio.doc.domain.repository

import com.kagzio.doc.domain.model.AnalysisInput
import com.kagzio.doc.domain.model.DocumentAnalysis

/** Names a document and summarises it from either OCR text or the page images. */
interface DocumentAnalyzer {
    suspend fun generateTitle(input: AnalysisInput): String = ""

    suspend fun analyse(input: AnalysisInput): DocumentAnalysis
}
