package com.kagzio.doc.presentation.document.components

import android.content.Context
import java.io.File
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

sealed interface SavedSignature {
    val id: String
    val createdAt: Long

    data class Image(
        override val id: String,
        val imagePath: String,
        override val createdAt: Long,
    ) : SavedSignature

    data class Text(
        override val id: String,
        val text: String,
        override val createdAt: Long,
    ) : SavedSignature
}

/**
 * Persists drawn, imported, and text signatures locally in app files storage
 * so they remain available across pages and documents until explicitly deleted.
 */
class SavedSignaturesStore(private val context: Context) {

    private val prefs = context.getSharedPreferences("saved_signatures_prefs", Context.MODE_PRIVATE)
    private val dir = File(context.filesDir, "saved_signatures").apply { mkdirs() }

    fun loadAll(): List<SavedSignature> {
        val raw = prefs.getString(KEY_ITEMS, null) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val result = mutableListOf<SavedSignature>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val type = obj.optString("type")
            val createdAt = obj.optLong("createdAt", 0L)
            when (type) {
                "image" -> {
                    val path = obj.optString("imagePath")
                    if (id.isNotBlank() && path.isNotBlank() && File(path).exists()) {
                        result.add(SavedSignature.Image(id = id, imagePath = path, createdAt = createdAt))
                    }
                }
                "text" -> {
                    val text = obj.optString("text")
                    if (id.isNotBlank() && text.isNotBlank()) {
                        result.add(SavedSignature.Text(id = id, text = text, createdAt = createdAt))
                    }
                }
            }
        }
        return result.sortedByDescending { it.createdAt }
    }

    fun saveImageSignature(sourcePath: String): List<SavedSignature> {
        val src = File(sourcePath)
        if (!src.exists()) return loadAll()
        val id = UUID.randomUUID().toString()
        val dest = File(dir, "sig_$id.png")
        runCatching { src.copyTo(dest, overwrite = true) }.getOrNull() ?: return loadAll()

        val updated = listOf(
            SavedSignature.Image(
                id = id,
                imagePath = dest.absolutePath,
                createdAt = System.currentTimeMillis(),
            ),
        ) + loadAll()
        persist(updated)
        return updated
    }

    fun saveTextSignature(text: String): List<SavedSignature> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return loadAll()
        val existing = loadAll().filterNot { it is SavedSignature.Text && it.text == trimmed }
        val updated = listOf(
            SavedSignature.Text(
                id = UUID.randomUUID().toString(),
                text = trimmed,
                createdAt = System.currentTimeMillis(),
            ),
        ) + existing
        persist(updated)
        return updated
    }

    fun delete(signature: SavedSignature): List<SavedSignature> {
        if (signature is SavedSignature.Image) {
            runCatching { File(signature.imagePath).delete() }
        }
        val updated = loadAll().filterNot { it.id == signature.id }
        persist(updated)
        return updated
    }

    fun clearAll() {
        runCatching { dir.listFiles()?.forEach { it.delete() } }
        prefs.edit().remove(KEY_ITEMS).apply()
    }

    private fun persist(items: List<SavedSignature>) {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("createdAt", item.createdAt)
            when (item) {
                is SavedSignature.Image -> {
                    obj.put("type", "image")
                    obj.put("imagePath", item.imagePath)
                }
                is SavedSignature.Text -> {
                    obj.put("type", "text")
                    obj.put("text", item.text)
                }
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_ITEMS, array.toString()).apply()
    }

    companion object {
        private const val KEY_ITEMS = "items"
    }
}
