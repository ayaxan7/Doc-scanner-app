package com.kagzio.doc.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kagzio.doc.domain.model.AnalysisInput
import com.kagzio.doc.domain.repository.ChatRole
import com.kagzio.doc.domain.repository.DocumentChatMessage
import com.kagzio.doc.domain.repository.DocumentChatRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

@HiltViewModel
class DocumentChatViewModel @Inject constructor(
    private val sessionHolder: DocumentChatSessionHolder,
    private val chatRepository: DocumentChatRepository,
) : ViewModel() {

    val state: StateFlow<DocumentChatSessionState> = sessionHolder.state

    private val _completedBytes = Channel<Long>(Channel.BUFFERED)
    val completedBytes: Flow<Long> = _completedBytes.receiveAsFlow()

    fun sendQuestion(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isEmpty()) return
        val current = sessionHolder.state.value
        val input = current.input ?: run {
            sessionHolder.setError("Document content is unavailable for AI chat.")
            return
        }
        if (current.isSending) return

        val history = current.messages
        sessionHolder.appendMessage(DocumentChatMessage(ChatRole.USER, question))
        sessionHolder.setSending(true)
        sessionHolder.setError(null)

        viewModelScope.launch {
            try {
                val reply = chatRepository.ask(
                    documentTitle = current.documentTitle.ifBlank { "Document" },
                    input = input,
                    history = history,
                    question = question,
                )
                sessionHolder.appendMessage(DocumentChatMessage(ChatRole.ASSISTANT, reply))
                _completedBytes.send(estimateBytes(input, question, reply))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                sessionHolder.setError(e.message ?: "Failed to get AI response.")
            } finally {
                sessionHolder.setSending(false)
            }
        }
    }

    fun dismissError() {
        sessionHolder.setError(null)
    }

    private fun estimateBytes(input: AnalysisInput, question: String, reply: String): Long {
        val docBytes = when (input) {
            is AnalysisInput.Text -> input.text.length.toLong()
            is AnalysisInput.Images -> input.paths.sumOf { File(it).length() }
        }
        return docBytes + question.length + reply.length
    }
}
