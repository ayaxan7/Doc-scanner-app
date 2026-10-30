package com.chirag.scanapp.data.ai

import com.chirag.scanapp.domain.model.AnalysisInput
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRequestFactoryTest {

    @Test
    fun `a text input carries the model, system prompt and ocr text`() {
        val body = JSONObject(
            ChatRequestFactory.create("gpt-4o-mini", AnalysisInput.Text("hello world")),
        )

        assertEquals("gpt-4o-mini", body.getString("model"))
        val messages = body.getJSONArray("messages")
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertEquals(
            AzureOpenAiConfig.SYSTEM_PROMPT,
            messages.getJSONObject(0).getString("content"),
        )
        assertEquals("user", messages.getJSONObject(1).getString("role"))
        val content = messages.getJSONObject(1).getJSONObject("content")
        assertEquals("text", content.getString("type"))
        assertTrue(content.getString("text").contains("hello world"))
    }

    @Test
    fun `structured outputs are requested by default`() {
        val body = JSONObject(
            ChatRequestFactory.create("gpt-4o-mini", AnalysisInput.Text("t")),
        )

        assertEquals("json_schema", body.getJSONObject("response_format").getString("type"))
        assertTrue(
            body.getJSONObject("response_format")
                .getJSONObject("json_schema")
                .getBoolean("strict"),
        )
    }

    @Test
    fun `structured outputs can be turned off`() {
        val body = JSONObject(
            ChatRequestFactory.create("gpt-4o-mini", AnalysisInput.Text("t"), structuredOutputs = false),
        )

        assertFalse(body.has("response_format"))
    }

    @Test
    fun `an image input sends one data url per page`() {
        val body = JSONObject(
            ChatRequestFactory.create(
                deployment = "gpt-4o-mini",
                input = AnalysisInput.Images(listOf("/p/1.jpg", "/p/2.jpg")),
                encodedImages = listOf("AAA", "BBB"),
            ),
        )

        val content = body.getJSONArray("messages")
            .getJSONObject(1)
            .getJSONArray("content")
        assertEquals("text", content.getJSONObject(0).getString("type"))
        assertEquals("image_url", content.getJSONObject(1).getString("type"))
        assertEquals(
            "data:image/jpeg;base64,AAA",
            content.getJSONObject(1).getJSONObject("image_url").getString("url"),
        )
        assertEquals(
            "data:image/jpeg;base64,BBB",
            content.getJSONObject(2).getJSONObject("image_url").getString("url"),
        )
    }

    @Test
    fun `the schema requires exactly the four analysis fields`() {
        val schema = JSONObject(AzureOpenAiConfig.RESPONSE_FORMAT)
            .getJSONObject("json_schema")
            .getJSONObject("schema")

        assertEquals(
            setOf("title", "summary", "keyPoints", "hashtags"),
            schema.getJSONArray("required").toStringSet(),
        )
        assertFalse(schema.getBoolean("additionalProperties"))
    }

    private fun JSONArray.toStringSet(): Set<String> =
        (0 until length()).map { getString(it) }.toSet()
}
