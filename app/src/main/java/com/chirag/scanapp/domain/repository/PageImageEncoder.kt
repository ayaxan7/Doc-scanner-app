package com.chirag.scanapp.domain.repository

/** Encodes a page image into a bounded JPEG for the AI request. */
interface PageImageEncoder {

    /** Returns JPEG bytes scaled so neither side exceeds [maxDimension], or null on failure. */
    fun encodeJpeg(imagePath: String, maxDimension: Int): ByteArray?
}
