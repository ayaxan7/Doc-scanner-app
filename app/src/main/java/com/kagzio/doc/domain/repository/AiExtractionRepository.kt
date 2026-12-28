package com.kagzio.doc.domain.repository

import com.kagzio.doc.domain.model.AnalysisInput

data class FormField(
    val label: String,
    val value: String,
)

data class ExtractedFormResult(
    val hasForm: Boolean,
    val fields: List<FormField>,
)

data class ExtractedTable(
    val title: String,
    val headers: List<String>,
    val rows: List<List<String>>,
)

data class ExtractedTablesResult(
    val tables: List<ExtractedTable>,
)

interface AiExtractionRepository {
    suspend fun extractForm(input: AnalysisInput): ExtractedFormResult
    suspend fun extractTables(input: AnalysisInput): ExtractedTablesResult
}
