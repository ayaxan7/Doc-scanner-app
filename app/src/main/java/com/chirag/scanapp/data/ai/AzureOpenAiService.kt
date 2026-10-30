package com.chirag.scanapp.data.ai

import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Azure OpenAI chat completions.
 *
 * The request body is produced by [ChatRequestFactory] rather than a data
 * class, because the payload differs between the OCR-text and the vision paths
 * and has to toggle `response_format` on retry. The response *envelope* is a
 * fixed contract, so it is deserialized here; the model's `content` is free
 * text and is handed to [AnalysisResponseParser.fromContent].
 */
interface AzureOpenAiService {

    @POST("deployments/{deployment}/chat/completions")
    suspend fun chat(
        @Header("api-key") apiKey: String,
        @Path("deployment") deployment: String,
        @Query("api-version") apiVersion: String,
        @Body body: RequestBody,
    ): Response<ChatCompletionEnvelope>
}
