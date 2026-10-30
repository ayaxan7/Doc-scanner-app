package com.chirag.scanapp.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AzureOpenAiConfigTest {

    @Test
    fun `a blank key means the feature is off`() {
        assertFalse(config(apiKey = "").isConfigured)
        assertFalse(config(endpoint = "").isConfigured)
        assertFalse(config(deployment = "").isConfigured)
        assertTrue(config().isConfigured)
    }

    @Test
    fun `a bare resource url becomes a retrofit base url under openai`() {
        assertEquals(
            "https://chirag-openai.openai.azure.com/openai/",
            config().baseUrl().toString(),
        )
    }

    @Test
    fun `a pasted target uri is normalised to the bare resource`() {
        val pasted = config(
            endpoint = "https://chirag-openai.openai.azure.com/openai/deployments/gpt-4o-mini",
        )

        assertEquals("https://chirag-openai.openai.azure.com", pasted.normalizedEndpoint())
        assertEquals(
            "https://chirag-openai.openai.azure.com/openai/",
            pasted.baseUrl().toString(),
        )
    }

    @Test
    fun `an endpoint already carrying openai v1 is stripped`() {
        val config = config(endpoint = "https://r.openai.azure.com/openai/v1")

        assertEquals("https://r.openai.azure.com", config.normalizedEndpoint())
    }

    @Test
    fun `trailing slashes are ignored`() {
        assertEquals(
            "https://r.openai.azure.com",
            config(endpoint = "https://r.openai.azure.com/").normalizedEndpoint(),
        )
    }

    private fun config(
        apiKey: String = "key",
        endpoint: String = "https://chirag-openai.openai.azure.com",
        deployment: String = "gpt-4o-mini",
    ) = AzureOpenAiConfig(apiKey, endpoint, deployment)
}
