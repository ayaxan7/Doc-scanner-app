package com.chirag.scanapp.domain.repository

import com.chirag.scanapp.domain.model.AnalysedCapture
import com.chirag.scanapp.domain.model.ImageSize
import com.chirag.scanapp.domain.model.PageFilter
import com.chirag.scanapp.domain.model.Quad

/**
 * Image operations behind the scan flow. Implementations may use Android
 * graphics types internally; the contract only deals in file paths and
 * [Quad]s so callers stay free of Bitmap handling.
 */
interface PageImageProcessor {

    /** Intrinsic size of the image at [sourcePath], or null when unreadable. */
    fun imageSize(sourcePath: String): ImageSize?

    /** Best-effort normalized document quad for [sourcePath], or null. */
    fun detectQuad(sourcePath: String): Quad?

    /** Reads size and quad in one pass. */
    fun analyse(sourcePath: String): AnalysedCapture?

    /** Writes a perspective-corrected copy of [sourcePath] to [outputPath]. */
    fun warp(sourcePath: String, quad: Quad, outputPath: String)

    /** Rotates the image at [sourcePath] by [degrees] (clockwise) and writes to [outputPath]. */
    fun rotate(sourcePath: String, degrees: Int, outputPath: String)

    /** Flips the image at [sourcePath] horizontally (mirror) and writes to [outputPath]. */
    fun flipHorizontal(sourcePath: String, outputPath: String)

    /** Transforms the image at [sourcePath] by [degrees] rotation and [zoomScale] factor, writing to [outputPath]. */
    fun transform(sourcePath: String, degrees: Float, zoomScale: Float, outputPath: String)

    /** Burns a text signature onto [sourcePath] at normalized coordinates and writes to [outputPath]. */
    fun burnTextSignature(
        sourcePath: String,
        text: String,
        normalizedX: Float,
        normalizedY: Float,
        scale: Float,
        degrees: Float,
        outputPath: String,
    )

    /** Burns an image signature (e.g. drawn or imported) onto [sourcePath] at normalized coordinates. */
    fun burnImageSignature(
        sourcePath: String,
        imagePath: String,
        normalizedX: Float,
        normalizedY: Float,
        scale: Float,
        degrees: Float,
        outputPath: String,
    ) {
        // Default no-op for backward compatibility with test fakes
    }

    /** Applies [filter] to the image at [sourcePath] and writes the result to [outputPath]. */
    fun applyFilter(sourcePath: String, filter: PageFilter, outputPath: String) {
        // Default no-op for backward compatibility with test fakes
    }
}
