package com.chirag.scanapp.data.ai

import com.chirag.scanapp.domain.model.AnalysisInput
import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds the chat-completions request body. Kept free of IO so the payload
 * shape can be asserted in tests. [encodedImages] are base64 JPEG payloads for
 * the vision fallback, in page order.
 */
internal object ChatRequestFactory {

    fun create(
        deployment: String,
        input: AnalysisInput,
        encodedImages: List<String> = emptyList(),
        structuredOutputs: Boolean = true,
    ): String = JSONObject()
        .put("model", deployment)
        .put("temperature", 0.2)
        .put("messages", JSONArray().put(systemMessage()).put(userMessage(input, encodedImages)))
        .apply { if (structuredOutputs) put("response_format", responseFormat()) }
        .toString()

    private fun systemMessage(): JSONObject = JSONObject()
        .put("role", "system")
        .put("content", AzureOpenAiConfig.SYSTEM_PROMPT)

    private fun userMessage(input: AnalysisInput, encodedImages: List<String>): JSONObject =
        when (input) {
            is AnalysisInput.Text -> JSONObject()
                .put("role", "user")
                .put(
                    "content",
                    JSONObject()
                        .put("type", "text")
                        .put("text", "Document text:\n${input.text}"),
                )

            is AnalysisInput.Images -> JSONObject()
                .put("role", "user")
                .put("content", JSONArray().apply {
                    put(JSONObject()
                        .put("type", "text")
                        .put("text", "Analyse every page of this scanned document."))
                    encodedImages.forEach { base64 ->
                        put(JSONObject()
                            .put("type", "image_url")
                            .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64")))
                    }
                })
        }

    private fun responseFormat(): JSONObject = JSONObject(AzureOpenAiConfig.RESPONSE_FORMAT)
}
