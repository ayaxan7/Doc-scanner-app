package com.chirag.scanapp.data.ai

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.domain.model.CategorizeInput
import com.chirag.scanapp.domain.model.Folder
import com.chirag.scanapp.domain.model.FolderCategoryResult
import com.chirag.scanapp.domain.repository.FolderCategorizer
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
 * Azure OpenAI folder categorization.
 * Given document content and existing folders, determines which folder the document belongs in.
 */
@Singleton
class AzureOpenAiFolderCategorizer @Inject constructor(
    private val config: AzureOpenAiConfig,
    private val imageEncoder: PageImageEncoder,
    private val service: AzureOpenAiService,
    private val dispatchers: AppDispatchers,
) : FolderCategorizer {

    override suspend fun categorize(input: CategorizeInput): FolderCategoryResult =
        withContext(dispatchers.io) {
            if (!config.isConfigured) {
                throw AppError.Ai(
                    "AI is not configured. Add your Azure OpenAI key to local.properties.",
                )
            }

            val existingFolders = when (input) {
                is CategorizeInput.Text -> input.existingFolders
                is CategorizeInput.Images -> input.existingFolders
            }

            val encodedImages = when (input) {
                is CategorizeInput.Text -> emptyList<String>()
                is CategorizeInput.Images -> input.paths.mapNotNull { path ->
                    imageEncoder.encodeJpeg(path, MAX_IMAGE_DIMENSION)?.let(::toBase64)
                }
            }

            val body = FolderCategorizeRequestFactory.create(
                deployment = config.deployment,
                input = input,
                encodedImages = encodedImages,
                existingFolders = existingFolders,
                structuredOutputs = true,
            ).toRequestBody(JSON_MEDIA_TYPE)

            val response = service.chat(
                apiKey = config.apiKey,
                deployment = config.deployment,
                apiVersion = AzureOpenAiConfig.API_VERSION,
                body = body,
            )

            if (response.isSuccessful) {
                val content = response.body()?.content()
                if (content.isNullOrBlank()) {
                    throw AppError.Ai("The AI returned an empty reply")
                }
                FolderCategoryResponseParser.fromContent(content)
            } else {
                val errorBody = response.errorBody()?.string().orEmpty()
                if (errorBody.contains("response_format")) {
                    throw AppError.Ai("The AI deployment does not support structured outputs")
                }
                Log.e("AzureOpenAiFolderCategorizer", "AI service error: ${response.code()} body=$errorBody")
                throw AppError.Ai("Failed to categorize document. Please try again.")
            }
        }

    private fun toBase64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        const val MAX_IMAGE_DIMENSION = 1600
    }
}
