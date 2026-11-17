package com.chirag.scanapp.data.ai

import com.chirag.scanapp.domain.model.FolderCategoryResult
import org.json.JSONObject

/** Turns the assistant message text of a folder-categorization reply into a FolderCategoryResult. */
internal object FolderCategoryResponseParser {

    fun fromContent(content: String): FolderCategoryResult {
        val object_ = JSONObject(content.jsonPayload())
        return FolderCategoryResult(
            folderLabel = object_.optString("folderLabel"),
            reason = object_.optString("reason"),
        )
    }

    /** Grabs the outermost {...} block, ignoring any fences or surrounding words. */
    private fun String.jsonPayload(): String {
        val start = indexOf('{')
        val end = lastIndexOf('}')
        require(start >= 0 && end > start) { "The AI did not return JSON" }
        return substring(start, end + 1)
    }
}
