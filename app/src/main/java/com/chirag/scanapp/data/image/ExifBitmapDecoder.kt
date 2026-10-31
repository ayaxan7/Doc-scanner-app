package com.chirag.scanapp.data.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import com.chirag.scanapp.domain.model.ImageSize
import java.io.File

/**
 * Reads a capture/page file with its EXIF orientation applied, so every caller
 * works in the upright, on-screen coordinate space instead of the sensor's.
 *
 * CameraX tags portrait photos with a rotation instead of rotating the pixels;
 * ignoring that tag made warped pages come out sideways and made the crop
 * overlay's fit rectangle disagree with the image Coil actually draws.
 */
internal object ExifBitmapDecoder {

    /** Dimensions after rotation, so 90°/270° captures report swapped axes. */
    fun orientedSize(path: String): ImageSize? {
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val (width, height) = orientedDimensions(
            width = bounds.outWidth,
            height = bounds.outHeight,
            orientation = orientationOf(file.absolutePath),
        )
        return ImageSize(width = width, height = height)
    }

    /** The EXIF orientation tag for [path], or NORMAL when absent/unreadable. */
    fun orientationOf(path: String): Int = runCatching {
        ExifInterface(path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    /** Rotates/flips [bitmap] into the upright orientation, recycling the input. */
    fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (oriented !== bitmap) bitmap.recycle()
        return oriented
    }

    /** Swaps the axes for the four orientations that rotate by a quarter turn. */
    fun orientedDimensions(width: Int, height: Int, orientation: Int): Pair<Int, Int> =
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90,
            ExifInterface.ORIENTATION_ROTATE_270,
            ExifInterface.ORIENTATION_TRANSPOSE,
            ExifInterface.ORIENTATION_TRANSVERSE -> height to width

            else -> width to height
        }
}
