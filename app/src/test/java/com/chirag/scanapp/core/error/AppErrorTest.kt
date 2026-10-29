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
