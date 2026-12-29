package com.kagzio.doc.presentation.chat

import com.kagzio.doc.domain.model.AnalysisInput
import com.kagzio.doc.domain.repository.DocumentChatMessage
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DocumentChatSessionState(
    val sessionKey: String = "",
    val sessionInstanceId: String = UUID.randomUUID().toString(),
    val documentTitle: String = "",
    val input: AnalysisInput? = null,
    val messages: List<DocumentChatMessage> = emptyList(),
    val isSending: Boolean = false,
    val error: String? = null,
    val isUnlimited: Boolean = false,
    val freeQuestionsRemaining: Int? = null,
    val limitReached: Boolean = false,
)

/**
 * In-memory chat session scoped to the active [com.kagzio.doc.presentation.document.DocumentScreen]
 * flow. Closing the chat screen, adding pages, or opening help keeps the conversation intact;
 * leaving the document screen clears it via [com.kagzio.doc.presentation.document.DocumentViewModel.onCleared].
 */
@Singleton
class DocumentChatSessionHolder @Inject constructor() {
    private val _state = MutableStateFlow(DocumentChatSessionState())
    val state: StateFlow<DocumentChatSessionState> = _state.asStateFlow()

    fun attachDocument(sessionKey: String, documentTitle: String, input: AnalysisInput) {
        _state.update { current ->
            if (current.sessionKey == sessionKey) {
                current.copy(documentTitle = documentTitle, input = input)
            } else {
                DocumentChatSessionState(
                    sessionKey = sessionKey,
                    documentTitle = documentTitle,
                    input = input,
                )
            }
        }
    }

    fun appendMessage(message: DocumentChatMessage) {
        _state.update { it.copy(messages = it.messages + message) }
    }

    fun setSending(sending: Boolean) {
        _state.update { it.copy(isSending = sending) }
    }

    fun setError(error: String?) {
        _state.update { it.copy(error = error) }
    }

    fun updateQuota(
        isUnlimited: Boolean,
        freeQuestionsRemaining: Int?,
        limitReached: Boolean,
    ) {
        _state.update {
            it.copy(
                isUnlimited = isUnlimited,
                freeQuestionsRemaining = freeQuestionsRemaining,
                limitReached = limitReached,
            )
        }
    }

    fun clear() {
        _state.value = DocumentChatSessionState()
    }
}
