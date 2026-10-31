package com.chirag.scanapp.data.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.chirag.scanapp.domain.repository.PageImageEncoder
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Decodes a page, downscales it and re-encodes it as JPEG for the AI request. */
@Singleton
class AndroidPageImageEncoder @Inject constructor() : PageImageEncoder {

    override fun encodeJpeg(imagePath: String, maxDimension: Int): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imagePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decoded = BitmapFactory.decodeFile(
            imagePath,
            BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds, maxDimension) },
        ) ?: return null

        // Send an upright image; a sideways one confuses the vision model.
        val bitmap = ExifBitmapDecoder.applyOrientation(
            decoded,
            ExifBitmapDecoder.orientationOf(imagePath),
        )

        return ByteArrayOutputStream().use { stream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
            bitmap.recycle()
            stream.toByteArray()
        }
    }

    /** Largest power-of-two sample size that keeps the long side within [maxDimension]. */
    private fun sampleSize(bounds: BitmapFactory.Options, maxDimension: Int): Int {
        var size = 1
        val longSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (longSide / (size * 2) >= maxDimension) size *= 2
        return size
    }

    private companion object {
        const val JPEG_QUALITY = 82
    }
}
