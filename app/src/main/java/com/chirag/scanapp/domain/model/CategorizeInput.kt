package com.chirag.scanapp.domain.model

/**
 * Input provided to the folder categorizer: either OCR/extracted document text,
 * or page image paths for vision-based analysis, plus the list of existing folders
 * so the AI can match against them.
 */
sealed interface CategorizeInput {

    data class Text(val text: String, val existingFolders: List<Folder>) : CategorizeInput

    data class Images(val paths: List<String>, val existingFolders: List<Folder>) : CategorizeInput
}

/**
 * Result of folder categorization: the suggested folder label and a short reason.
 * The id is derived in code by normalizing the label.
 */
data class FolderCategoryResult(
    /** Suggested folder display name, e.g. "Bills" or "Tax Documents 2026". */
    val folderLabel: String,
    /** Short explanation of why this folder was chosen. */
    val reason: String,
)
