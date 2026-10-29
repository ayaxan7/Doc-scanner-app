package com.chirag.scanapp.domain.model

/**
 * Quadrilateral in a coordinate space chosen by the caller (bitmap pixels or
 * normalized 0..1). Points are ordered top-left, top-right, bottom-right,
 * bottom-left — the order expected by the perspective warp.
 */
data class Quad(
    val tl: Point,
    val tr: Point,
    val br: Point,
    val bl: Point,
) {

    data class Point(val x: Float, val y: Float)

    fun asList(): List<Point> = listOf(tl, tr, br, bl)

    fun normalized(): Quad = map { (x, y) -> Point(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f)) }

    fun map(transform: (Point) -> Point): Quad {
        val (a, b, c, d) = asList().map(transform)
        return Quad(a, b, c, d)
    }

    companion object {
        fun fromList(points: List<Point>): Quad {
            require(points.size == 4) { "A quad requires exactly 4 points, got ${points.size}" }
            val (tl, tr, br, bl) = points
            return Quad(tl, tr, br, bl)
        }

        fun fullFrame(width: Float, height: Float): Quad = Quad(
            tl = Point(0f, 0f),
            tr = Point(width, 0f),
            br = Point(width, height),
            bl = Point(0f, height),
        )
    }
}
