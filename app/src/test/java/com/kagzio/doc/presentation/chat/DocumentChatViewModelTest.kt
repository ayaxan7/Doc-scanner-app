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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentChatViewModelTest {

    private val dispatcher = StandardTestDispatcher()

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

        val firstVm = DocumentChatViewModel(holder, repo)
        firstVm.sendQuestion("What is the total due?")
        advanceUntilIdle()

        val secondVm = DocumentChatViewModel(holder, repo)
        assertEquals(2, secondVm.state.value.messages.size)
        assertEquals(ChatRole.USER, secondVm.state.value.messages[0].role)
        assertEquals("What is the total due?", secondVm.state.value.messages[0].text)
        assertEquals(ChatRole.ASSISTANT, secondVm.state.value.messages[1].role)
        assertEquals("The total due is $120.00.", secondVm.state.value.messages[1].text)

        holder.clear()
        assertTrue(secondVm.state.value.messages.isEmpty())
    }
}
