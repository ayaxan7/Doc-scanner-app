package com.chirag.scanapp.data.ai

import com.google.gson.annotations.SerializedName

/**
 * The transport shape of a chat-completions reply: strict and fully modeled,
 * unlike the model's `content`, which is free text that may be wrapped in code
 * fences or prose and is therefore parsed separately.
 *
 * Every field carries [SerializedName] so R8 cannot rename them out from under
 * Gson in release builds.
 */
data class ChatCompletionEnvelope(
    @SerializedName("choices") val choices: List<Choice>? = null,
) {

    /** The first choice's message text, or null when the reply was empty. */
    fun content(): String? = choices?.firstOrNull()?.message?.content

    data class Choice(
        @SerializedName("message") val message: Message? = null,
    )

    data class Message(
        @SerializedName("content") val content: String? = null,
    )
}
