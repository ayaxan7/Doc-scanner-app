package com.kagzio.doc.data.ai

import com.kagzio.doc.domain.model.CategorizeInput
import com.kagzio.doc.domain.model.Folder
import org.json.JSONArray
import org.json.JSONObject

/**
 * Builds the chat-completions request body for folder categorization.
 * The system message includes the list of existing folders injected at request time.
 */
internal object FolderCategorizeRequestFactory {

    fun create(
        deployment: String,
        input: CategorizeInput,
        encodedImages: List<String> = emptyList(),
        existingFolders: List<Folder> = when (input) {
            is CategorizeInput.Text -> input.existingFolders
            is CategorizeInput.Images -> input.existingFolders
        },
        structuredOutputs: Boolean = true,
    ): String = JSONObject()
        .put("model", deployment)
        .put("temperature", 0.2)
        .put("messages", JSONArray().put(systemMessage(existingFolders)).put(userMessage(input, encodedImages)))
        .apply { if (structuredOutputs) put("response_format", responseFormat()) }
        .toString()

    private fun systemMessage(existingFolders: List<Folder>): JSONObject = JSONObject()
        .put("role", "system")
        .put("content", AzureOpenAiConfig.folderCategorizerSystemPrompt(existingFolders))

    private fun userMessage(input: CategorizeInput, encodedImages: List<String>): JSONObject =
        when (input) {
            is CategorizeInput.Text -> JSONObject()
                .put("role", "user")
                .put("content", "Document text:\n${input.text}")

            is CategorizeInput.Images -> JSONObject()
                .put("role", "user")
                .put("content", JSONArray().apply {
                    put(JSONObject()
                        .put("type", "text")
                        .put("text", "Categorize this scanned document into the most appropriate folder."))
                    encodedImages.forEach { base64 ->
                        put(JSONObject()
                            .put("type", "image_url")
                            .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64")))
                    }
                })
        }

    private fun responseFormat(): JSONObject = JSONObject(AzureOpenAiConfig.FOLDER_CATEGORIZER_RESPONSE_FORMAT)
}
