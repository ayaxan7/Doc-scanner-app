package com.kagzio.doc.domain.model

/**
 * Structured result of reading a scanned document: a human name, a short
 * summary, the most important points and searchable hashtags.
 */
data class DocumentAnalysis(
    val title: String,
    val summary: String,
    val keyPoints: List<String>,
    val hashtags: List<String>,
) {
    companion object {
        const val MAX_KEY_POINTS = 6
        const val MAX_HASHTAGS = 4

        /**
         * Names a model tends to invent when it cannot read a real title. They
         * carry no information, so they are treated as blank and the caller can
         * fall back to a date-based name.
         */
        val GENERIC_TITLES = setOf(
            "scanned document",
            "scanned documents",
            "scanned document analysis",
            "scan document",
            "scan document analysis",
            "document",
            "document analysis",
            "untitled",
            "untitled document",
            "scanned page",
            "xlsx document",
            "csv document",
            "docx document",
            "doc document",
            "xls document",
        )

        /** Returns true if [title] is blank or matches a known generic placeholder name. */
        fun isGenericTitle(title: String): Boolean {
            val normalized = title.lowercase()
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()
            return normalized.isBlank() || normalized in GENERIC_TITLES
        }

        /**
         * Builds an analysis from raw model output, dropping blanks and enforcing
         * the display limits so the UI never has to.
         */
        fun create(
            title: String,
            summary: String,
            keyPoints: List<String>,
            hashtags: List<String>,
        ): DocumentAnalysis = DocumentAnalysis(
            title = title.trim().takeUnless { isGenericTitle(it) }.orEmpty(),
            summary = summary.trim(),
            keyPoints = keyPoints.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_KEY_POINTS),
            hashtags = hashtags.map { it.trim().removePrefix("#").removePrefix("@") }
                .filter { it.isNotEmpty() }
                .map { it.lowercase() }
                .distinct()
                .take(MAX_HASHTAGS),
        )
    }
}
