package com.chirag.scanapp.core.error

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppErrorTest {

    @Test
    fun `from keeps existing app errors unchanged`() {
        assertSame(AppError.Database, AppError.from(AppError.Database))
        assertSame(AppError.Storage, AppError.from(AppError.Storage))
        assertSame(AppError.Network, AppError.from(AppError.Network))
    }

    @Test
    fun `ai errors keep their reason`() {
        val error = AppError.from(AppError.Ai("the deployment is missing"))
        assertTrue(error is AppError.Ai)
        assertEquals("the deployment is missing", (error as AppError.Ai).reason)
        assertEquals("the deployment is missing", error.message)
    }

    @Test
    fun `from maps io exceptions to storage`() {
        assertSame(AppError.Storage, AppError.from(IOException("no space")))
    }

    @Test
    fun `from maps unexpected exceptions to unknown preserving cause`() {
        val cause = RuntimeException("unexpected")
        val error = AppError.from(cause)
        assertTrue(error is AppError.Unknown)
        assertSame(cause, (error as AppError.Unknown).throwable)
        assertEquals("unexpected", error.message)
    }

    @Test
    fun `unknown without message keeps fallback message`() {
        val error = AppError.from(RuntimeException())
        assertEquals("An unexpected error occurred", error.message)
    }
}
