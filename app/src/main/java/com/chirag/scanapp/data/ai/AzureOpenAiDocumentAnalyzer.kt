package com.chirag.scanapp.data.ai

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.domain.model.AnalysisInput
import com.chirag.scanapp.domain.model.DocumentAnalysis
import com.chirag.scanapp.domain.repository.DocumentAnalyzer
import com.chirag.scanapp.domain.repository.PageImageEncoder
import android.util.Log
import com.google.gson.JsonParseException
import java.io.IOException
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Azure OpenAI document analysis. Prefers structured outputs and falls back to
 * plain JSON mode when the deployment rejects the schema.
 */
@Singleton
class AzureOpenAiDocumentAnalyzer @Inject constructor(
    private val config: AzureOpenAiConfig,
    private val imageEncoder: PageImageEncoder,
    private val service: AzureOpenAiService,
    private val dispatchers: AppDispatchers,
) : DocumentAnalyzer {

    override suspend fun analyse(input: AnalysisInput): DocumentAnalysis =
        withContext(dispatchers.io) {
            if (!config.isConfigured) {
                throw AppError.Ai(
                    "AI is not configured. Add your Azure OpenAI key to local.properties.",
                )
            }
            val encodedImages = when (input) {
                is AnalysisInput.Text -> emptyList()
                is AnalysisInput.Images -> input.paths.mapNotNull { path ->
                    imageEncoder.encodeJpeg(path, MAX_IMAGE_DIMENSION)?.let(::toBase64)
                }
            }
            val raw = when (val reply = send(input, encodedImages, structuredOutputs = true)) {
                is Reply.Content -> reply.text
                Reply.SchemaRejected -> retryInJsonMode(input, encodedImages)
                is Reply.Failed -> throw reply.error
            }
            runCatching { AnalysisResponseParser.fromContent(raw) }
                .getOrElse { throw AppError.Ai("The AI returned an unreadable document") }
        }

    /** Deployment predates structured outputs: resend with plain JSON mode. */
    private suspend fun retryInJsonMode(
        input: AnalysisInput,
        encodedImages: List<String>,
    ): String = when (val retry = send(input, encodedImages, structuredOutputs = false)) {
        is Reply.Content -> retry.text
        Reply.SchemaRejected ->
            throw AppError.Ai("The AI deployment does not support structured outputs")
        is Reply.Failed -> throw retry.error
    }

    /** Sends one chat-completions request and classifies the reply. */
    private suspend fun send(
        input: AnalysisInput,
        encodedImages: List<String>,
        structuredOutputs: Boolean,
    ): Reply {
        val body = ChatRequestFactory.create(
            deployment = config.deployment,
            input = input,
            encodedImages = encodedImages,
            structuredOutputs = structuredOutputs,
        ).toRequestBody(JSON_MEDIA_TYPE)

        return try {
            val response = service.chat(
                apiKey = config.apiKey,
                deployment = config.deployment,
                apiVersion = AzureOpenAiConfig.API_VERSION,
                body = body,
            )
            if (response.isSuccessful) {
                val content = response.body()?.content()
                if (content.isNullOrBlank()) {
                    Reply.Failed(AppError.Ai("The AI returned an empty reply"))
                } else {
                    Reply.Content(content)
                }
            } else {
                val errorBody = response.errorBody()?.string().orEmpty()
                if (errorBody.contains("response_format")) {
                    Reply.SchemaRejected
                } else {
                    Log.e("AzureOpenAi", "AI service error: ${response.code()} body=$errorBody")
                    Reply.Failed(AppError.Ai("Failed to analyze document. Please try again."))
                }
            }
        } catch (@Suppress("SwallowedException") io: IOException) {
            Reply.Failed(AppError.Network)
        } catch (@Suppress("SwallowedException") parse: JsonParseException) {
            Reply.Failed(AppError.Ai("The AI returned an unreadable reply"))
        }
    }

    private fun toBase64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    /** A classified chat reply; keeps the schema-rejection signal out of messages. */
    private sealed interface Reply {
        data class Content(val text: String) : Reply
        data object SchemaRejected : Reply
        data class Failed(val error: AppError) : Reply
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val MAX_IMAGE_DIMENSION = 1600
    }
}
