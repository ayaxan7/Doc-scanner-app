package com.chirag.scanapp.presentation.ui.screens.scan

import android.graphics.Bitmap
import android.graphics.PointF
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Best-effort document quad detection: Otsu-binarizes the (downscaled) photo,
 * assumes the page is the dominant bright region, and takes the four extreme
 * bright pixels as corners. Returns null when the result fails validation so
 * callers can fall back to a full-frame quad.
 */
object DocumentCornerDetector {

    private const val WORK_WIDTH = 400
    private const val MIN_AREA_RATIO = 0.15f
    private const val MIN_COVERAGE_RATIO = 0.25f

    fun detect(bitmap: Bitmap): List<PointF>? {
        val (work, scaleX, scaleY) = downscale(bitmap) ?: return null
        val w = work.width
        val h = work.height
        val pixels = IntArray(w * h)
        work.getPixels(pixels, 0, w, 0, 0, w, h)

        val gray = FloatArray(w * h) { i ->
            val c = pixels[i]
            val r = (c shr 16 and 0xFF)
            val g = (c shr 8 and 0xFF)
            val b = (c and 0xFF)
            0.299f * r + 0.587f * g + 0.114f * b
        }

        val threshold = otsuThreshold(gray)
        val bright = BooleanArray(w * h) { gray[it] >= threshold }

        // Row/column coverage of bright pixels -> rough page bounding box.
        val rowCoverage = IntArray(h)
        val colCoverage = IntArray(w)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if (bright[row + x]) {
                    rowCoverage[y]++
                    colCoverage[x]++
                }
            }
        }
        val maxRowCov = rowCoverage.max()
        val maxColCov = colCoverage.max()
        if (maxRowCov == 0 || maxColCov == 0) return null

        var top = 0; var bottom = h - 1
        while (top < h && rowCoverage[top] < maxRowCov * MIN_COVERAGE_RATIO) top++
        while (bottom > top && rowCoverage[bottom] < maxRowCov * MIN_COVERAGE_RATIO) bottom--
        var left = 0; var right = w - 1
        while (left < w && colCoverage[left] < maxColCov * MIN_COVERAGE_RATIO) left++
        while (right > left && colCoverage[right] < maxColCov * MIN_COVERAGE_RATIO) right--

        if (right - left < w / 20f || bottom - top < h / 20f) return null

        // Extreme bright pixels within the bounding box = quad corners.
        var tl: PointF? = null; var tr: PointF? = null
        var br: PointF? = null; var bl: PointF? = null
        var tlScore = Float.MAX_VALUE; var trScore = Float.MIN_VALUE
        var brScore = Float.MIN_VALUE; var blScore = Float.MIN_VALUE

        for (y in top..bottom) {
            val row = y * w
            for (x in left..right) {
                if (!bright[row + x]) continue
                val fx = x.toFloat(); val fy = y.toFloat()
                val sTl = fx + fy
                if (sTl < tlScore) { tlScore = sTl; tl = PointF(fx, fy) }
                val sTr = fx - fy
                if (sTr > trScore) { trScore = sTr; tr = PointF(fx, fy) }
                val sBr = fx + fy
                if (sBr > brScore) { brScore = sBr; br = PointF(fx, fy) }
                val sBl = fy - fx
                if (sBl > blScore) { blScore = sBl; bl = PointF(fx, fy) }
            }
        }

        val quad = listOfNotNull(tl, tr, br, bl)
        if (quad.size != 4) return null
        if (!isValidQuad(quad, w.toFloat(), h.toFloat())) return null

        return quad.map { PointF(it.x * scaleX, it.y * scaleY) }
    }

    private fun downscale(bitmap: Bitmap): Triple<Bitmap, Float, Float>? {
        if (bitmap.width < 64 || bitmap.height < 64) return null
        val scale = WORK_WIDTH.toFloat() / bitmap.width
        if (scale >= 1f) return Triple(bitmap, 1f, 1f)
        val w = max(1, (bitmap.width * scale).toInt())
        val h = max(1, (bitmap.height * scale).toInt())
        return Triple(Bitmap.createScaledBitmap(bitmap, w, h, false), bitmap.width / w.toFloat(), bitmap.height / h.toFloat())
    }

    private fun otsuThreshold(gray: FloatArray): Float {
        val histogram = IntArray(256)
        for (v in gray) {
            val b = v.toInt().coerceIn(0, 255)
            histogram[b]++
        }
        val total = gray.size
        var sum = 0f
        for (i in 0..255) sum += i * histogram[i]
        var sumB = 0f
        var wB = 0
        var best = 0f
        var bestVar = -1f
        for (i in 0..255) {
            wB += histogram[i]
            if (wB == 0) continue
            val wF = total - wB
            if (wF == 0) break
            sumB += i * histogram[i]
            val mB = sumB / wB
            val mF = (sum - sumB) / wF
            val variance = wB.toFloat() * wF * (mB - mF) * (mB - mF)
            if (variance > bestVar) { bestVar = variance; best = i.toFloat() }
        }
        return best
    }

    private fun isValidQuad(q: List<PointF>, w: Float, h: Float): Boolean {
        val (tl, tr, br, bl) = q
        for (p in q) {
            if (p.x < 0 || p.y < 0 || p.x > w || p.y > h) return false
        }
        // Convexity: all cross products of consecutive edges share a sign.
        var sign = 0
        for (i in q.indices) {
            val a = q[i]
            val b = q[(i + 1) % 4]
            val c = q[(i + 2) % 4]
            val cross = (b.x - a.x) * (c.y - b.y) - (b.y - a.y) * (c.x - b.x)
            if (abs(cross) < 1e-3f) continue
            val s = if (cross > 0) 1 else -1
            if (sign == 0) sign = s else if (sign != s) return false
        }
        val area = abs(
            (tl.x * tr.y - tr.x * tl.y) +
                (tr.x * br.y - br.x * tr.y) +
                (br.x * bl.y - bl.x * br.y) +
                (bl.x * tl.y - tl.x * bl.y)
        ) / 2f
        if (area < w * h * MIN_AREA_RATIO) return false
        // Reject degenerate: the "quad" should roughly fill the detected box.
        val width = max(max(tr.x, br.x) - min(tl.x, bl.x), 1f)
        val height = max(max(bl.y, br.y) - min(tl.y, tr.y), 1f)
        return area >= width * height * 0.4f
    }
}
