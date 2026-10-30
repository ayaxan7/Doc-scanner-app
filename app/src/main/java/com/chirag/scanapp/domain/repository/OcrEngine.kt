package com.chirag.scanapp.domain.repository

/**
 * On-device text extraction for a single page image. Implemented with ML Kit;
 * returns an empty string when the page holds no readable text.
 */
interface OcrEngine {

    suspend fun extractText(imagePath: String): String
}
