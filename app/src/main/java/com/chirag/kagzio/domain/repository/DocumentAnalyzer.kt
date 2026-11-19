package com.chirag.kagzio.domain.repository

import com.chirag.kagzio.domain.model.AnalysisInput
import com.chirag.kagzio.domain.model.DocumentAnalysis

/** Names a document and summarises it from either OCR text or the page images. */
interface DocumentAnalyzer {

    suspend fun analyse(input: AnalysisInput): DocumentAnalysis
}
