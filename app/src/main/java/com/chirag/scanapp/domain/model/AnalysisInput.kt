package com.chirag.scanapp.domain.model

/**
 * What the AI is given to work with. [Text] is the on-device OCR result;
 * [Images] is used when OCR produced nothing usable.
 */
sealed interface AnalysisInput {

    data class Text(val text: String) : AnalysisInput

    data class Images(val paths: List<String>) : AnalysisInput
}
