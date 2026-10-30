package com.chirag.scanapp.domain.model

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
         * Builds an analysis from raw model output, dropping blanks and enforcing
         * the display limits so the UI never has to.
         */
        fun create(
            title: String,
            summary: String,
            keyPoints: List<String>,
            hashtags: List<String>,
        ): DocumentAnalysis = DocumentAnalysis(
            title = title.trim(),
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
