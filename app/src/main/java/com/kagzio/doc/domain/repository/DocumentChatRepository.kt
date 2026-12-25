package com.kagzio.doc.domain.repository

import com.kagzio.doc.domain.model.AnalysisInput

enum class ChatRole {
    USER,
    ASSISTANT,
}

data class DocumentChatMessage(
    val role: ChatRole,
    val text: String,
)

/**
 * Document-scoped AI chat backed by the active document's content.
 */
interface DocumentChatRepository {
    suspend fun ask(
        documentTitle: String,
        input: AnalysisInput,
        history: List<DocumentChatMessage>,
        question: String,
    ): String
}
