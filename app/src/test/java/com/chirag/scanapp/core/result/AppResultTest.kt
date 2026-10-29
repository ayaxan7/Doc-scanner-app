package com.chirag.scanapp.core.result

import com.chirag.scanapp.core.error.AppError
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AppResultTest {

    @Test
    fun `success exposes value`() {
        val result: AppResult<Int> = AppResult.Success(42)
        assertEquals(42, result.getOrNull())
        assertTrue(result.isSuccess)
        assertNull(result.errorOrNull())
    }

    @Test
    fun `failure exposes error and null value`() {
        val result: AppResult<Int> = AppResult.Failure(AppError.Database)
        assertNull(result.getOrNull())
        assertSame(AppError.Database, result.errorOrNull())
        assertTrue(!result.isSuccess)
    }

    @Test
    fun `map transforms success only`() {
        val mapped = AppResult.Success(2).map { it * 3 }
        assertEquals(AppResult.Success(6), mapped)

        val failed: AppResult<Int> = AppResult.Failure(AppError.Storage)
        assertSame(AppError.Storage, failed.map { it * 3 }.errorOrNull())
    }

    @Test
    fun `fold and getOrElse pick matching branch`() {
        assertEquals("ok", AppResult.Success(1).fold({ "ok" }, { "bad" }))
        assertEquals("bad", AppResult.Failure(AppError.NotFound).fold({ "ok" }, { "bad" }))
        assertEquals(7, AppResult.Success(7).getOrElse { -1 })
        assertEquals(-1, AppResult.Failure(AppError.NotFound).getOrElse { -1 })
    }

    @Test
    fun `resultOf wraps successful value`() = runTest {
        val result = resultOf { "value" }
        assertEquals(AppResult.Success("value"), result)
    }

    @Test
    fun `resultOf maps io failures to storage error`() = runTest {
        val result = resultOf<Unit> { throw IOException("disk full") }
        assertEquals(AppError.Storage, result.errorOrNull())
    }

    @Test
    fun `resultOf maps unknown failures to unknown error keeping cause`() = runTest {
        val cause = IllegalStateException("boom")
        val error = resultOf<Unit> { throw cause }.errorOrNull()
        assertTrue(error is AppError.Unknown)
        assertSame(cause, (error as AppError.Unknown).throwable)
    }

    @Test(expected = CancellationException::class)
    fun `resultOf rethrows cancellation`() = runTest {
        resultOf<Unit> { throw CancellationException("cancelled") }
    }
}
