package com.chirag.scanapp.data.ai

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.result.AppResult
import com.chirag.scanapp.core.result.fold
import com.chirag.scanapp.core.result.getOrElse
import com.chirag.scanapp.domain.model.AnalysisInput
import com.chirag.scanapp.domain.model.DocumentAnalysis
import com.chirag.scanapp.domain.repository.DocumentAnalyzer
import com.chirag.scanapp.domain.repository.PageImageEncoder
import com.google.gson.JsonParseException
import java.io.IOException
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
            val raw = chat(input, encodedImages, structuredOutputs = true).fold(
                onSuccess = { it },
                onFailure = { error ->
                    if (error is AppError.Ai && error.reason.contains("response_format")) {
                        // Deployment predates structured outputs: retry as JSON mode.
                        chat(input, encodedImages, structuredOutputs = false)
                            .getOrElse { throw it }
                    } else {
                        throw error
                    }
                },
            )
            runCatching { AnalysisResponseParser.fromContent(raw) }
                .getOrElse { throw AppError.Ai("The AI returned an unreadable document") }
        }

    /** Sends one chat-completions request and unwraps the first message's text. */
    private suspend fun chat(
        input: AnalysisInput,
        encodedImages: List<String>,
        structuredOutputs: Boolean,
    ): AppResult<String> {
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
                if (content == null) {
                    AppResult.Failure(AppError.Ai("The AI returned an empty reply"))
                } else {
                    AppResult.Success(content)
                }
            } else {
                val errorBody = response.errorBody()?.string().orEmpty()
                AppResult.Failure(
                    AppError.Ai(
                        if (errorBody.contains("response_format")) {
                            "The AI deployment does not support structured outputs"
                        } else {
                            "The AI service returned ${response.code()}"
                        },
                    ),
                )
            }
        } catch (@Suppress("SwallowedException") io: IOException) {
            AppResult.Failure(AppError.Network)
        } catch (@Suppress("SwallowedException") parse: JsonParseException) {
            AppResult.Failure(AppError.Ai("The AI returned an unreadable reply"))
        }
    }

    private fun toBase64(bytes: ByteArray): String =
        android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val MAX_IMAGE_DIMENSION = 1600
    }
}
