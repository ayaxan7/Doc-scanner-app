package com.chirag.scanapp.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class QuadTest {

    private val quad = Quad(
        tl = Quad.Point(0f, 0f),
        tr = Quad.Point(10f, 0f),
        br = Quad.Point(10f, 20f),
        bl = Quad.Point(0f, 20f),
    )

    @Test
    fun `fromList keeps top-left to bottom-left order`() {
        val points = listOf(
            Quad.Point(1f, 1f),
            Quad.Point(2f, 2f),
            Quad.Point(3f, 3f),
            Quad.Point(4f, 4f),
        )
        val rebuilt = Quad.fromList(points)
        assertEquals(points, rebuilt.asList())
        assertEquals(Quad.Point(1f, 1f), rebuilt.tl)
        assertEquals(Quad.Point(4f, 4f), rebuilt.bl)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `fromList rejects anything other than four points`() {
        Quad.fromList(listOf(Quad.Point(0f, 0f), Quad.Point(1f, 1f), Quad.Point(2f, 2f)))
    }

    @Test
    fun `fullFrame spans the whole coordinate space`() {
        assertEquals(
            Quad(
                tl = Quad.Point(0f, 0f),
                tr = Quad.Point(100f, 0f),
                br = Quad.Point(100f, 50f),
                bl = Quad.Point(0f, 50f),
            ),
            Quad.fullFrame(100f, 50f),
        )
    }

    @Test
    fun `normalized clamps points into the unit square`() {
        val clamped = Quad(
            tl = Quad.Point(-5f, 0.5f),
            tr = Quad.Point(1f, -2f),
            br = Quad.Point(4f, 4f),
            bl = Quad.Point(0.25f, 0.25f),
        ).normalized()

        assertEquals(Quad.Point(0f, 0.5f), clamped.tl)
        assertEquals(Quad.Point(1f, 0f), clamped.tr)
        assertEquals(Quad.Point(1f, 1f), clamped.br)
        assertEquals(Quad.Point(0.25f, 0.25f), clamped.bl)
    }

    @Test
    fun `map transforms every point`() {
        val shifted = quad.map { Quad.Point(it.x + 1f, it.y + 2f) }
        assertEquals(Quad.Point(1f, 2f), shifted.tl)
        assertEquals(Quad.Point(11f, 2f), shifted.tr)
        assertEquals(Quad.Point(11f, 22f), shifted.br)
        assertEquals(Quad.Point(1f, 22f), shifted.bl)
    }
}
