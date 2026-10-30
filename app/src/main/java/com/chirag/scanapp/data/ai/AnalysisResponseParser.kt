package com.chirag.scanapp.data.ai

import com.chirag.scanapp.domain.model.DocumentAnalysis
import org.json.JSONObject

/** Turns the assistant message text of a chat-completions reply into an analysis. */
internal object AnalysisResponseParser {

    /** Accepts raw JSON, ```-fenced JSON, or JSON surrounded by prose. */
    fun fromContent(content: String): DocumentAnalysis {
        val object_ = JSONObject(content.jsonPayload())
        val title = object_.optString("title")
        val summary = object_.optString("summary")
        require(title.isNotBlank() || summary.isNotBlank()) { "The AI returned an empty document" }
        return DocumentAnalysis.create(
            title = title.ifBlank { "Scanned document" },
            summary = summary,
            keyPoints = object_.stringList("keyPoints"),
            hashtags = object_.stringList("hashtags"),
        )
    }

    /** Grabs the outermost {...} block, ignoring any fences or surrounding words. */
    private fun String.jsonPayload(): String {
        val start = indexOf('{')
        val end = lastIndexOf('}')
        require(start >= 0 && end > start) { "The AI did not return JSON" }
        return substring(start, end + 1)
    }

    private fun JSONObject.stringList(key: String): List<String> {
        val array = optJSONArray(key) ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            array.optString(index).takeIf { it.isNotBlank() }
        }
    }
}
