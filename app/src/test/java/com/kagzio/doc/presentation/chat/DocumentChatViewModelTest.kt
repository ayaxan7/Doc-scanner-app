package com.kagzio.doc.presentation.chat

import com.kagzio.doc.domain.model.AnalysisInput
import com.kagzio.doc.domain.repository.ChatRole
import com.kagzio.doc.domain.repository.DocumentChatMessage
import com.kagzio.doc.domain.repository.DocumentChatRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentChatViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private class InMemoryQuotaStore : ChatSessionQuotaStore {
        private val counts = mutableMapOf<String, Int>()
        override fun getUsedCount(accountKey: String, sessionInstanceId: String): Int =
            counts["$accountKey:$sessionInstanceId"] ?: 0

        override fun incrementUsedCount(accountKey: String, sessionInstanceId: String): Int {
            val k = "$accountKey:$sessionInstanceId"
            val next = (counts[k] ?: 0) + 1
            counts[k] = next
            return next
        }

        override fun clearSession(accountKey: String, sessionInstanceId: String) {
            counts.remove("$accountKey:$sessionInstanceId")
        }
    }

    private class FakeEntitlementChecker(
        var unlimited: Boolean = false,
        var accountKey: String = "guest",
    ) : ChatEntitlementChecker {
        override suspend fun isUnlimited(): Boolean = unlimited
        override fun currentAccountKey(): String = accountKey
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `sendQuestion appends user and assistant messages and preserves session across ViewModels`() = runTest(dispatcher) {
        val holder = DocumentChatSessionHolder()
        holder.attachDocument(
            sessionKey = "1:/doc.pdf",
            documentTitle = "Invoice",
            input = AnalysisInput.Text("Total due: $120.00"),
        )
        val repo = object : DocumentChatRepository {
            override suspend fun ask(
                documentTitle: String,
                input: AnalysisInput,
                history: List<DocumentChatMessage>,
                question: String,
            ): String = "The total due is $120.00."
        }
        val quotaStore = InMemoryQuotaStore()
        val checker = FakeEntitlementChecker(unlimited = false, accountKey = "user-1")

        val firstVm = DocumentChatViewModel(holder, repo, quotaStore, checker)
        firstVm.sendQuestion("What is the total due?")
        advanceUntilIdle()

        val secondVm = DocumentChatViewModel(holder, repo, quotaStore, checker)
        advanceUntilIdle()
        assertEquals(2, secondVm.state.value.messages.size)
        assertEquals(ChatRole.USER, secondVm.state.value.messages[0].role)
        assertEquals("What is the total due?", secondVm.state.value.messages[0].text)
        assertEquals(ChatRole.ASSISTANT, secondVm.state.value.messages[1].role)
        assertEquals("The total due is $120.00.", secondVm.state.value.messages[1].text)
        assertEquals(2, secondVm.state.value.freeQuestionsRemaining)
        assertFalse(secondVm.state.value.limitReached)

        holder.clear()
        assertTrue(secondVm.state.value.messages.isEmpty())
    }

    @Test
    fun `free user is limited to 3 successful questions per session and failed requests do not count`() = runTest(dispatcher) {
        val holder = DocumentChatSessionHolder()
        holder.attachDocument("1:/doc.pdf", "Doc", AnalysisInput.Text("Hello"))
        var shouldFail = false
        var askCalls = 0
        val repo = object : DocumentChatRepository {
            override suspend fun ask(
                documentTitle: String,
                input: AnalysisInput,
                history: List<DocumentChatMessage>,
                question: String,
            ): String {
                askCalls++
                if (shouldFail) throw IllegalStateException("Network error")
                return "Answer $askCalls"
            }
        }
        val quotaStore = InMemoryQuotaStore()
        val checker = FakeEntitlementChecker(unlimited = false, accountKey = "guest")
        val vm = DocumentChatViewModel(holder, repo, quotaStore, checker)
        advanceUntilIdle()
        assertEquals(3, vm.state.value.freeQuestionsRemaining)

        // Failed question should not consume allowance.
        shouldFail = true
        vm.sendQuestion("Q1 fail")
        advanceUntilIdle()
        assertEquals(3, vm.state.value.freeQuestionsRemaining)
        assertFalse(vm.state.value.limitReached)

        // 3 successful questions exhaust the session allowance.
        shouldFail = false
        vm.sendQuestion("Q1")
        advanceUntilIdle()
        assertEquals(2, vm.state.value.freeQuestionsRemaining)

        vm.sendQuestion("Q2")
        advanceUntilIdle()
        assertEquals(1, vm.state.value.freeQuestionsRemaining)

        vm.sendQuestion("Q3")
        advanceUntilIdle()
        assertEquals(0, vm.state.value.freeQuestionsRemaining)
        assertTrue(vm.state.value.limitReached)

        // 4th question is blocked without calling repository.
        val callsBefore = askCalls
        vm.sendQuestion("Q4")
        advanceUntilIdle()
        assertEquals(callsBefore, askCalls)
        assertTrue(vm.state.value.limitReached)

        // Leaving document and starting a new session resets allowance to 3.
        holder.clear()
        holder.attachDocument("1:/doc.pdf", "Doc", AnalysisInput.Text("Hello"))
        vm.refreshQuota()
        advanceUntilIdle()
        assertEquals(3, vm.state.value.freeQuestionsRemaining)
        assertFalse(vm.state.value.limitReached)
    }

    @Test
    fun `unlimited user can ask more than 3 questions`() = runTest(dispatcher) {
        val holder = DocumentChatSessionHolder()
        holder.attachDocument("1:/doc.pdf", "Doc", AnalysisInput.Text("Hello"))
        var askCalls = 0
        val repo = object : DocumentChatRepository {
            override suspend fun ask(
                documentTitle: String,
                input: AnalysisInput,
                history: List<DocumentChatMessage>,
                question: String,
            ): String = "Reply ${++askCalls}"
        }
        val quotaStore = InMemoryQuotaStore()
        val checker = FakeEntitlementChecker(unlimited = true, accountKey = "paid-user")
        val vm = DocumentChatViewModel(holder, repo, quotaStore, checker)
        advanceUntilIdle()

        repeat(5) { idx ->
            vm.sendQuestion("Q$idx")
            advanceUntilIdle()
        }
        assertEquals(5, askCalls)
        assertTrue(vm.state.value.isUnlimited)
        assertNull(vm.state.value.freeQuestionsRemaining)
        assertFalse(vm.state.value.limitReached)
    }
}
