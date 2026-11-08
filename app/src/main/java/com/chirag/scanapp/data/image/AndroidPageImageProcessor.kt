package com.chirag.scanapp.data.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import com.chirag.scanapp.domain.model.AnalysedCapture
import com.chirag.scanapp.domain.model.ImageSize
import com.chirag.scanapp.domain.model.PageFilter
import com.chirag.scanapp.domain.model.Quad
import com.chirag.scanapp.domain.repository.PageImageProcessor
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.sqrt

@Singleton
class AndroidPageImageProcessor @Inject constructor() : PageImageProcessor {

    override fun imageSize(sourcePath: String): ImageSize? =
        ExifBitmapDecoder.orientedSize(sourcePath)

    override fun detectQuad(sourcePath: String): Quad? {
        val bitmap = decodeSampledBitmap(sourcePath) ?: return null
        val points = DocumentCornerDetector.detect(bitmap) ?: return null
        val width = bitmap.width.toFloat()
        val height = bitmap.height.toFloat()
        return Quad.fromList(points.map { Quad.Point(it.x / width, it.y / height) })
    }

    override fun analyse(sourcePath: String): AnalysedCapture? {
        val size = imageSize(sourcePath) ?: return null
        return AnalysedCapture(imageSize = size, quad = detectQuad(sourcePath))
    }

    override fun warp(sourcePath: String, quad: Quad, outputPath: String) {
        val bitmap = decodeSampledBitmap(sourcePath)
            ?: throw IllegalStateException("Could not read capture at $sourcePath")
        val outFile = File(outputPath)
        outFile.parentFile?.mkdirs()
        warpQuadToFile(bitmap, quad, outFile)
    }

    override fun rotate(sourcePath: String, degrees: Int, outputPath: String) {
        val bitmap = decodeSampledBitmap(sourcePath)
            ?: throw IllegalStateException("Could not read capture at $sourcePath")
        val outFile = File(outputPath)
        outFile.parentFile?.mkdirs()
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        val rotated = Bitmap.createBitmap(
            bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
        )
        if (rotated !== bitmap) bitmap.recycle()
        FileOutputStream(outFile).use { stream ->
            rotated.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        }
        rotated.recycle()
    }

    override fun flipHorizontal(sourcePath: String, outputPath: String) {
        val bitmap = decodeSampledBitmap(sourcePath)
            ?: throw IllegalStateException("Could not read capture at $sourcePath")
        val outFile = File(outputPath)
        outFile.parentFile?.mkdirs()
        // scaleX = -1 mirrors horizontally around the vertical centre axis
        val matrix = Matrix().apply { postScale(-1f, 1f, bitmap.width / 2f, bitmap.height / 2f) }
        val flipped = Bitmap.createBitmap(
            bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
        )
        if (flipped !== bitmap) bitmap.recycle()
        FileOutputStream(outFile).use { stream ->
            flipped.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        }
        flipped.recycle()
    }

    override fun transform(sourcePath: String, degrees: Float, zoomScale: Float, outputPath: String) {
        val bitmap = decodeSampledBitmap(sourcePath)
            ?: throw IllegalStateException("Could not read capture at $sourcePath")
        val outFile = File(outputPath)
        outFile.parentFile?.mkdirs()

        val width = bitmap.width
        val height = bitmap.height
        val outputBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        val matrix = Matrix().apply {
            postScale(zoomScale, zoomScale, width / 2f, height / 2f)
            postRotate(degrees, width / 2f, height / 2f)
        }
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        canvas.drawBitmap(bitmap, matrix, paint)

        if (bitmap !== outputBitmap) bitmap.recycle()
        FileOutputStream(outFile).use { stream ->
            outputBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        }
        outputBitmap.recycle()
    }

    override fun burnTextSignature(
        sourcePath: String,
        text: String,
        normalizedX: Float,
        normalizedY: Float,
        scale: Float,
        degrees: Float,
        outputPath: String,
    ) {
        val bitmap = decodeSampledBitmap(sourcePath)
            ?: throw IllegalStateException("Could not read capture at $sourcePath")
        val outFile = File(outputPath)
        outFile.parentFile?.mkdirs()

        val width = bitmap.width
        val height = bitmap.height
        val outputBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(bitmap, 0f, 0f, null)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#1E293B")
            isDither = true
            isSubpixelText = true
            textAlign = Paint.Align.CENTER
            typeface = try {
                android.graphics.Typeface.create("cursive", android.graphics.Typeface.NORMAL)
            } catch (e: Exception) {
                android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.ITALIC)
            }
            textSize = (width * 0.065f) * scale
        }

        val textBounds = android.graphics.Rect()
        paint.getTextBounds(text, 0, text.length, textBounds)
        val verticalOffset = textBounds.height() / 2f - textBounds.bottom

        val centerX = normalizedX.coerceIn(0f, 1f) * width
        val centerY = normalizedY.coerceIn(0f, 1f) * height

        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.rotate(degrees)
        canvas.drawText(text, 0f, verticalOffset, paint)
        canvas.restore()

        if (bitmap !== outputBitmap) bitmap.recycle()
        FileOutputStream(outFile).use { stream ->
            outputBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        }
        outputBitmap.recycle()
    }

    override fun burnImageSignature(
        sourcePath: String,
        imagePath: String,
        normalizedX: Float,
        normalizedY: Float,
        scale: Float,
        degrees: Float,
        outputPath: String,
    ) {
        val bitmap = decodeSampledBitmap(sourcePath)
            ?: throw IllegalStateException("Could not read capture at $sourcePath")
        val signFile = File(imagePath)
        if (!signFile.exists()) {
            // If signature file is missing, just copy source to output
            val outFile = File(outputPath).apply { parentFile?.mkdirs() }
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
            }
            bitmap.recycle()
            return
        }
        val signBitmap = BitmapFactory.decodeFile(signFile.absolutePath)
        if (signBitmap == null) {
            val outFile = File(outputPath).apply { parentFile?.mkdirs() }
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
            }
            bitmap.recycle()
            return
        }

        val outFile = File(outputPath)
        outFile.parentFile?.mkdirs()

        val width = bitmap.width
        val height = bitmap.height
        val outputBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(bitmap, 0f, 0f, null)

        val baseWidth = width * 0.35f
        val targetWidth = baseWidth * scale
        val targetHeight = if (signBitmap.width > 0) {
            targetWidth * (signBitmap.height.toFloat() / signBitmap.width.toFloat())
        } else {
            targetWidth
        }

        val centerX = normalizedX.coerceIn(0f, 1f) * width
        val centerY = normalizedY.coerceIn(0f, 1f) * height

        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.rotate(degrees)
        val dstRect = android.graphics.RectF(
            -targetWidth / 2f,
            -targetHeight / 2f,
            targetWidth / 2f,
            targetHeight / 2f
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(signBitmap, null, dstRect, paint)
        canvas.restore()

        if (bitmap !== outputBitmap) bitmap.recycle()
        signBitmap.recycle()
        FileOutputStream(outFile).use { stream ->
            outputBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        }
        outputBitmap.recycle()
    }

    override fun applyFilter(sourcePath: String, filter: PageFilter, outputPath: String) {
        if (filter == PageFilter.ORIGINAL) {
            // Original = no processing; just copy the source file.
            val src = File(sourcePath)
            val dst = File(outputPath).apply { parentFile?.mkdirs() }
            src.copyTo(dst, overwrite = true)
            return
        }
        val bitmap = decodeSampledBitmap(sourcePath)
            ?: throw IllegalStateException("Could not read image at $sourcePath")
        val outFile = File(outputPath)
        outFile.parentFile?.mkdirs()

        val width = bitmap.width
        val height = bitmap.height
        val outputBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(colorMatrixForFilter(filter))
        canvas.drawBitmap(bitmap, 0f, 0f, paint)

        // For SHARP, apply an unsharp-mask-style sharpening pass.
        if (filter == PageFilter.SHARP) {
            applySharpen(outputBitmap)
        }

        if (bitmap !== outputBitmap) bitmap.recycle()
        FileOutputStream(outFile).use { stream ->
            outputBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        }
        outputBitmap.recycle()
    }

    /** Returns a [ColorMatrix] for the given [filter] type. */
    private fun colorMatrixForFilter(filter: PageFilter): ColorMatrix = when (filter) {
        PageFilter.ORIGINAL -> ColorMatrix() // identity
        PageFilter.VIBRANT -> {
            // Warm subtle vibrant tone with sharp contrast
            val saturation = ColorMatrix().apply { setSaturation(1.25f) }
            val contrast = ColorMatrix().apply {
                val scale = 1.12f
                val translate = (1f - scale) * 127.5f
                set(floatArrayOf(
                    scale, 0f, 0f, 0f, translate + 4f,
                    0f, scale, 0f, 0f, translate + 2f,
                    0f, 0f, scale, 0f, translate - 2f,
                    0f, 0f, 0f, 1f, 0f
                ))
            }
            saturation.apply { postConcat(contrast) }
        }
        PageFilter.SOFT_TONE -> {
            // Soft cyan/teal paper tone as shown in the preview screenshot
            ColorMatrix(floatArrayOf(
                0.83f, 0f, 0f, 0f, 18f,
                0f, 0.93f, 0f, 0f, 22f,
                0f, 0f, 0.93f, 0f, 22f,
                0f, 0f, 0f, 1f, 0f
            ))
        }
        PageFilter.SHARP -> {
            // Grayscale slate tone with heightened contrast
            val grayscale = ColorMatrix().apply { setSaturation(0f) }
            val slate = ColorMatrix(floatArrayOf(
                0.58f, 0f, 0f, 0f, 20f,
                0f, 0.58f, 0f, 0f, 20f,
                0f, 0f, 0.58f, 0f, 20f,
                0f, 0f, 0f, 1f, 0f
            ))
            grayscale.apply { postConcat(slate) }
        }
    }

    /**
     * In-place 3×3 unsharp-mask sharpening. Simple but effective for scanned text.
     */
    private fun applySharpen(bitmap: Bitmap) {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 3 || h < 3) return

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val output = IntArray(w * h)

        // Copy border pixels as-is
        for (x in 0 until w) {
            output[x] = pixels[x]
            output[(h - 1) * w + x] = pixels[(h - 1) * w + x]
        }
        for (y in 0 until h) {
            output[y * w] = pixels[y * w]
            output[y * w + w - 1] = pixels[y * w + w - 1]
        }

        // 3×3 sharpen kernel: centre = 5, cardinals = -1
        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val idx = y * w + x
                val c = pixels[idx]
                val t = pixels[idx - w]
                val b = pixels[idx + w]
                val l = pixels[idx - 1]
                val r = pixels[idx + 1]

                val aVal = (c shr 24) and 0xFF
                val rVal = clamp255((((c shr 16) and 0xFF) * 5) - (((t shr 16) and 0xFF) + ((b shr 16) and 0xFF) + ((l shr 16) and 0xFF) + ((r shr 16) and 0xFF)))
                val gVal = clamp255((((c shr 8) and 0xFF) * 5) - (((t shr 8) and 0xFF) + ((b shr 8) and 0xFF) + ((l shr 8) and 0xFF) + ((r shr 8) and 0xFF)))
                val bVal = clamp255(((c and 0xFF) * 5) - ((t and 0xFF) + (b and 0xFF) + (l and 0xFF) + (r and 0xFF)))

                output[idx] = (aVal shl 24) or (rVal shl 16) or (gVal shl 8) or bVal
            }
        }
        bitmap.setPixels(output, 0, w, 0, 0, w, h)
    }

    private fun clamp255(value: Int): Int = value.coerceIn(0, 255)

    private fun decodeSampledBitmap(path: String, maxDimension: Int = 0): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val maxDim = if (maxDimension > 0) maxDimension else maxAllowedDimension()
        var sampleSize = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / sampleSize > maxDim) sampleSize *= 2

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return null
        return ExifBitmapDecoder.applyOrientation(
            decoded,
            ExifBitmapDecoder.orientationOf(file.absolutePath),
        )
    }

    /**
     * Perspective-warps the quad (normalized 0..1 coords) into a rectangle and
     * writes it as a JPEG to [outFile]. Throws when the warp cannot be done.
     */
    private fun warpQuadToFile(bitmap: Bitmap, quad: Quad, outFile: File) {
        val width = bitmap.width.toFloat()
        val height = bitmap.height.toFloat()
        val points = quad.asList()
        val src = FloatArray(8)
        for (i in 0 until 4) {
            src[i * 2] = points[i].x.coerceIn(0f, 1f) * width
            src[i * 2 + 1] = points[i].y.coerceIn(0f, 1f) * height
        }

        // Output size = average of opposite edge lengths.
        val top = distance(src[0], src[1], src[2], src[3])
        val bottom = distance(src[6], src[7], src[4], src[5])
        val left = distance(src[0], src[1], src[6], src[7])
        val right = distance(src[2], src[3], src[4], src[5])
        var outWidth = ((top + bottom) / 2f).toInt().coerceAtLeast(MIN_OUTPUT_EDGE)
        var outHeight = ((left + right) / 2f).toInt().coerceAtLeast(MIN_OUTPUT_EDGE)

        // Keep the warped page within the maximum resolution supported by the device.
        val maxDim = maxAllowedDimension()
        if (outWidth > maxDim || outHeight > maxDim) {
            val scale = maxDim.toFloat() / max(outWidth, outHeight)
            outWidth = (outWidth * scale).toInt().coerceAtLeast(MIN_OUTPUT_EDGE)
            outHeight = (outHeight * scale).toInt().coerceAtLeast(MIN_OUTPUT_EDGE)
        }

        val dst = floatArrayOf(
            0f, 0f,
            outWidth.toFloat(), 0f,
            outWidth.toFloat(), outHeight.toFloat(),
            0f, outHeight.toFloat(),
        )

        val matrix = Matrix()
        matrix.setPolyToPoly(src, 0, dst, 0, 4)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isFilterBitmap = true
            isDither = true
            shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        (paint.shader as BitmapShader).setLocalMatrix(matrix)

        val output = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        Canvas(output).drawPaint(paint)

        FileOutputStream(outFile).use { stream ->
            output.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
        }
        output.recycle()
    }

    private fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        return sqrt(dx * dx + dy * dy)
    }

    private companion object {
        const val MIN_OUTPUT_EDGE = 32
        const val JPEG_QUALITY = 100

        /** Computes the maximum resolution allowed based on device available heap memory. */
        fun maxAllowedDimension(): Int {
            val maxMemoryMb = Runtime.getRuntime().maxMemory() / (1024 * 1024)
            return when {
                maxMemoryMb >= 512 -> 8192 // High-end devices: full 8K / 50MP+
                maxMemoryMb >= 256 -> 6144 // Mid-range: 6K
                else -> 4096               // Baseline: 4K UHD
            }
        }
    }
}
