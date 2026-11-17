package com.chirag.scanapp.core.util

import com.chirag.scanapp.domain.model.Folder

/**
 * Normalizes a folder label into a stable, URL-safe slug used as the folder id.
 *
 * Rules:
 * - lowercase the label
 * - replace any non-alphanumeric runs with a single `_`
 * - trim leading/trailing `_`
 * - cap at 50 characters
 * - fall back to "folder" when the result is blank
 */
object FolderSlug {

    fun normalize(label: String): String {
        return label
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(50)
            .takeIf { it.isNotBlank() } ?: "folder"
    }

    /**
     * Finds the best matching existing folder for a suggested label.
     * Returns null when no match is found, in which case a new folder should be created.
     */
    fun findBestMatch(
        suggestedLabel: String,
        existingFolders: List<Folder>,
    ): Folder? {
        val trimmed = suggestedLabel.trim()
        val normalized = normalize(trimmed)
        if (normalized.isBlank()) return null

        // Exact id match
        existingFolders.find { it.id == normalized }?.let { return it }

        // Exact label match (case-insensitive)
        existingFolders.find {
            it.label.lowercase().trim() == trimmed.lowercase().trim()
        }?.let { return it }

        // Normalized id match against existing folder labels
        existingFolders.find {
            normalize(it.label) == normalized
        }?.let { return it }

        return null
    }
}
