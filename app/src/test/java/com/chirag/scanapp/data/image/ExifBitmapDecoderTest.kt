package com.chirag.scanapp.data.image

import org.junit.Assert.assertEquals
import org.junit.Test

class ExifBitmapDecoderTest {

    @Test
    fun `orientations without a quarter turn keep the axes`() {
        listOf(1, 2, 3, 4).forEach { orientation ->
            assertEquals(400 to 300, ExifBitmapDecoder.orientedDimensions(400, 300, orientation))
        }
    }

    @Test
    fun `quarter turns swap the axes`() {
        listOf(5, 6, 7, 8).forEach { orientation ->
            assertEquals(300 to 400, ExifBitmapDecoder.orientedDimensions(400, 300, orientation))
        }
    }
}
