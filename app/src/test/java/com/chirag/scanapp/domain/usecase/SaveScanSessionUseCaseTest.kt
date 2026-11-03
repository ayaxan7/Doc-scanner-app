package com.chirag.scanapp.domain.usecase

import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.errorOrNull
import com.chirag.scanapp.testing.FakeScanSessionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SaveScanSessionUseCaseTest {

    private val dispatcher = StandardTestDispatcher()
    private val session = FakeScanSessionRepository()

    private val useCase = SaveScanSessionUseCase(session)

    @Test
    fun `commits the scan session`() = runTest(dispatcher) {
        useCase()

        assertEquals(1, session.committedCount)
        assertEquals(0, session.discardedCount)
    }

    @Test
    fun `commit failure is reported as a failure`() = runTest(dispatcher) {
        session.failCommit = AppError.Storage

        val outcome = useCase()

        assertSame(AppError.Storage, outcome.errorOrNull())
        assertEquals(0, session.committedCount)
    }
}
