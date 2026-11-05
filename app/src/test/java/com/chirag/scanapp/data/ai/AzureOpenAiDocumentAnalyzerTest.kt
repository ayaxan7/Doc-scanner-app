package com.chirag.scanapp.data.ai

import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.domain.model.AnalysisInput
import com.chirag.scanapp.testing.FakePageImageEncoder
import com.chirag.scanapp.testing.TestDispatchers
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Exercises the Azure OpenAI call end to end against a real HTTP server, so the
 * URL, the `api-key` header, the `api-version` query and the response envelope
 * are all verified rather than assumed.
 */
class AzureOpenAiDocumentAnalyzerTest {

    private val server = MockWebServer()
    private val encoder = FakePageImageEncoder(bytes = byteArrayOf(1, 2, 3))

    @Before
    fun setUp() {
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `a successful reply hits the deployment with the key, version and ocr text`() =
        runTest {
            server.enqueue(MockResponse().setBody(analysisBody(analysisContent())))

            val analysis = analyzer().analyse(AnalysisInput.Text("hello world"))

            assertEquals("October Invoice", analysis.title)
            assertEquals("An invoice from Acme.", analysis.summary)
            assertEquals(listOf("Total 120", "Due 31 Oct"), analysis.keyPoints)
            assertEquals(listOf("invoice", "billing"), analysis.hashtags)

            val request = takeRequest()
            assertEquals(
                "/openai/deployments/gpt-4o-mini/chat/completions?api-version=2024-10-21",
                request.path,
            )
            assertEquals("test-key", request.getHeader("api-key"))
            assertTrue(request.body.readUtf8().contains("hello world"))
        }

    @Test
    fun `structured outputs are requested by default`() = runTest {
        server.enqueue(MockResponse().setBody(analysisBody(analysisContent())))

        analyzer().analyse(AnalysisInput.Text("t"))

        assertTrue(takeRequest().body.readUtf8().contains("\"response_format\""))
    }

    @Test
    fun `a deployment that rejects the schema is retried in plain json mode`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(400)
                .setBody("""{"error":{"code":"invalid","message":"response_format is not supported"}}"""),
        )
        server.enqueue(MockResponse().setBody(analysisBody(analysisContent())))

        val analysis = analyzer().analyse(AnalysisInput.Text("t"))

        assertEquals("October Invoice", analysis.title)

        val first = takeRequest().body.readUtf8()
        val second = takeRequest().body.readUtf8()
        assertTrue(first.contains("\"response_format\""))
        assertFalse(second.contains("\"response_format\""))
    }

    @Test
    fun `an error that is not about the schema is surfaced without a retry`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500).setBody("boom"))

        val error = expectThrows(AppError.Ai::class.java) {
            analyzer().analyse(AnalysisInput.Text("t"))
        }

        assertEquals("Failed to analyze document. Please try again.", error.reason)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a dropped connection maps to a network error`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        val error = expectThrows(AppError.Network::class.java) {
            analyzer(client = clientThatDoesNotRetry()).analyse(AnalysisInput.Text("t"))
        }

        assertEquals(AppError.Network, error)
    }

    @Test
    fun `an empty key fails before any request is sent`() = runTest {
        val error = expectThrows(AppError.Ai::class.java) {
            analyzer(apiKey = "").analyse(AnalysisInput.Text("t"))
        }

        assertTrue(error.reason.contains("not configured"))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `an image input is sent as one data url per encoded page`() = runTest {
        server.enqueue(MockResponse().setBody(analysisBody(analysisContent())))

        analyzer().analyse(AnalysisInput.Images(listOf("/p/1.jpg", "/p/2.jpg")))

        // Base64 of [1, 2, 3] with no line wrapping.
        val body = takeRequest().body.readUtf8()
        assertTrue(body.contains("data:image/jpeg;base64,AQID"))
        assertEquals(listOf("/p/1.jpg" to 1600, "/p/2.jpg" to 1600), encoder.calls)
    }

    @Test
    fun `a 200 with no message content is rejected`() = runTest {
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":""}}]}"""))

        val error = expectThrows(AppError.Ai::class.java) {
            analyzer().analyse(AnalysisInput.Text("t"))
        }

        assertEquals("The AI returned an empty reply", error.reason)
    }

    private fun TestScope.analyzer(
        apiKey: String = "test-key",
        client: OkHttpClient = OkHttpClient(),
    ) = AzureOpenAiDocumentAnalyzer(
        config = AzureOpenAiConfig(
            apiKey = apiKey,
            endpoint = server.url("/").toString(),
            deployment = DEPLOYMENT,
        ),
        imageEncoder = encoder,
        service = service(client),
        dispatchers = TestDispatchers(UnconfinedTestDispatcher(testScheduler)),
    )

    private fun service(client: OkHttpClient): AzureOpenAiService = Retrofit.Builder()
        .baseUrl(AzureOpenAiConfig("k", server.url("/").toString(), DEPLOYMENT).baseUrl())
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(AzureOpenAiService::class.java)

    /** OkHttp retries dropped connections by default; this test needs it not to. */
    private fun clientThatDoesNotRetry(): OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(false)
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .build()

    private fun takeRequest() = server.takeRequest(5, TimeUnit.SECONDS)
        ?: error("The analyzer did not send a request")

    private suspend fun <T : Throwable> expectThrows(
        type: Class<T>,
        block: suspend () -> Unit,
    ): T {
        try {
            block()
        } catch (throwable: Throwable) {
            if (type.isInstance(throwable)) return type.cast(throwable)
            throw throwable
        }
        throw AssertionError("Expected ${type.simpleName} to be thrown")
    }

    private fun analysisBody(content: String): String = JSONObject()
        .put(
            "choices",
            JSONArray().put(
                JSONObject()
                    .put("message", JSONObject().put("role", "assistant").put("content", content)),
            ),
        )
        .toString()

    private fun analysisContent(): String = JSONObject()
        .put("title", "October Invoice")
        .put("summary", "An invoice from Acme.")
        .put("keyPoints", JSONArray(listOf("Total 120", "Due 31 Oct")))
        .put("hashtags", JSONArray(listOf("invoice", "billing")))
        .toString()

    private companion object {
        const val DEPLOYMENT = "gpt-4o-mini"
    }
}
