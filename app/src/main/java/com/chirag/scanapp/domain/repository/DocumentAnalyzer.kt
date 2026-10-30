package com.chirag.scanapp.domain.repository

import com.chirag.scanapp.domain.model.AnalysisInput
import com.chirag.scanapp.domain.model.DocumentAnalysis

/** Names a document and summarises it from either OCR text or the page images. */
interface DocumentAnalyzer {

    suspend fun analyse(input: AnalysisInput): DocumentAnalysis
}
