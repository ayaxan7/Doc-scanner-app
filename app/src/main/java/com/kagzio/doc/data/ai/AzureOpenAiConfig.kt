package com.kagzio.doc.data.ai

import com.kagzio.doc.domain.model.DocumentAnalysis
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Owns the Azure OpenAI endpoint and how a request body is turned into JSON. */
data class AzureOpenAiConfig(
    val apiKey: String,
    val endpoint: String,
    val deployment: String,
) {

    /** Blank key or endpoint means the feature is simply turned off. */
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() && endpoint.isNotBlank() && deployment.isNotBlank()

    /**
     * Retrofit base URL. Retrofit resolves the per-deployment path and the
     * `api-version` query off this, so it must end with `/openai/`.
     */
    fun baseUrl(): HttpUrl =
        "${normalizedEndpoint()}/openai/".toHttpUrl()

    /**
     * Accepts either the bare resource URL or one that already carries an
     * `/openai/...` suffix, so pasting the portal's Target URI just works.
     */
    fun normalizedEndpoint(): String {
        val base = endpoint.trim().trimEnd('/')
        val marker = base.lastIndexOf("/openai/")
        return if (marker > 0) base.substring(0, marker) else base
    }

    companion object {
        /** Azure OpenAI API version the deployment is queried with. */
        const val API_VERSION = "2024-10-21"

        /** Prompt shared by both the OCR-text and the image paths. */
        const val SYSTEM_PROMPT =
            "You are a document assistant inside a mobile scanning app. " +
                "Read the document and reply with JSON only, matching this schema exactly: " +
                "{\"title\": string, \"summary\": string, " +
                "\"keyPoints\": string[], \"hashtags\": string[]}. " +
                "title is a specific name for THIS document in 3-7 words: reuse the heading, " +
                "issuer, subject, amount or date actually written on it " +
                "(for example \"Acme October Invoice\", \"Lease Agreement - Flat 4B\", " +
                "\"Blood Test Results\"). Never answer with a generic name such as " +
                "\"Scanned Document\", \"Document Analysis\" or \"Untitled\". " +
                "If the image is not a document, title it after the visible object or scene, " +
                "such as Painted Wall or Green Wall With Cable. Do not invent text or a document type. " +
                "Never put an apology, refusal, or inability-to-analyze message in the title. " +
                "For unclear images use a neutral visual title such as Blurred Photo. " +
                "summary is 5-6 sentences describing what the document contains. " +
                "keyPoints has 5-6 short standalone bullets of the most important facts. " +
                "hashtags has 3-4 single-word tags without the # prefix. " +
                "Never invent details that are not visible in the document."

        val RESPONSE_FORMAT: String = """
            {
              "type": "json_schema",
              "json_schema": {
                "name": "document_analysis",
                "strict": true,
                "schema": {
                  "type": "object",
                  "properties": {
                    "title": { "type": "string" },
                    "summary": { "type": "string" },
                    "keyPoints": {
                      "type": "array",
                      "items": { "type": "string" },
                      "minItems": ${DocumentAnalysis.MAX_KEY_POINTS},
                      "maxItems": ${DocumentAnalysis.MAX_KEY_POINTS}
                    },
                    "hashtags": {
                      "type": "array",
                      "items": { "type": "string" },
                      "minItems": ${DocumentAnalysis.MAX_HASHTAGS},
                      "maxItems": ${DocumentAnalysis.MAX_HASHTAGS}
                    }
                  },
                  "required": ["title", "summary", "keyPoints", "hashtags"],
                  "additionalProperties": false
                }
              }
            }
        """.trimIndent()

        /** Builds the system prompt for folder categorization by injecting the list of existing folders. */
        fun folderCategorizerSystemPrompt(existingFolders: List<com.kagzio.doc.domain.model.Folder>): String {
            val foldersList = existingFolders.joinToString("\n") {
                "- ${it.id}: ${it.label} - ${it.description}"
            }
            return """
                You are a document categorizer inside a mobile scanning app.
                Given a document's content and a list of existing folders, determine which folder the document belongs in.

                Existing folders (id: label - description):
                $foldersList

                Instructions:
                - If the document fits one of the existing folders, return that folder's label.
                - If it doesn't fit any existing folder, suggest a new folder with a short, descriptive name (preferably 1 word, max 2 words).
                - Prefer single-word names (for example "Taxes", "Medical", "Bills", "Contracts", "Notes", "IDs").
                - Keep folder names specific and recognizable.
                - Never return a generic name such as "Documents", "Scanned Document", "Untitled", or "Miscellaneous".
                - Reply with JSON only, matching this schema exactly:
                  {"folderLabel": string, "reason": string}
                - folderLabel is the folder name to use.
                - reason is a one-sentence explanation of why this folder was chosen.
                """.trimIndent()
        }

        /** Response format schema for folder categorization. */
        val FOLDER_CATEGORIZER_RESPONSE_FORMAT: String = """
            {
              "type": "json_schema",
              "json_schema": {
                "name": "folder_categorization",
                "strict": true,
                "schema": {
                  "type": "object",
                  "properties": {
                    "folderLabel": { "type": "string" },
                    "reason": { "type": "string" }
                  },
                  "required": ["folderLabel", "reason"],
                  "additionalProperties": false
                }
              }
            }
        """.trimIndent()
    }
}
