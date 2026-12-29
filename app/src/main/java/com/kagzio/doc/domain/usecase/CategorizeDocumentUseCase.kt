package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.dispatchers.AppDispatchers
import android.graphics.Color as AndroidColor
import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.core.util.FolderSlug
import com.kagzio.doc.domain.model.CategorizeInput
import com.kagzio.doc.domain.model.Folder
import com.kagzio.doc.domain.model.FolderCategoryResult
import com.kagzio.doc.domain.repository.FolderCategorizer
import com.kagzio.doc.domain.repository.FolderRepository
import javax.inject.Inject
import kotlinx.coroutines.withContext

/**
 * Categorizes a document into a folder based on its content.
 *
 * Receives document text (OCR or extracted) or page images, plus the list of existing folders.
 * Calls the AI to get a suggested folder label, normalizes and deduplicates it in code,
 * creates a new folder if none matches, and returns the resulting [Folder].
 */
class CategorizeDocumentUseCase @Inject constructor(
    private val folderCategorizer: FolderCategorizer,
    private val folderRepository: FolderRepository,
    private val dispatchers: AppDispatchers,
) {

    suspend operator fun invoke(
        documentText: String?,
        imagePaths: List<String> = emptyList(),
    ): AppResult<Folder> = withContext(dispatchers.io) {
        resultOf {
            val existingFolders = folderRepository.getAllFolders()

            val input = when {
                imagePaths.isNotEmpty() -> CategorizeInput.Images(paths = imagePaths, existingFolders = existingFolders)
                documentText?.isNotBlank() == true -> CategorizeInput.Text(text = documentText, existingFolders = existingFolders)
                else -> CategorizeInput.Text(text = "", existingFolders = existingFolders)
            }

            val categorization: FolderCategoryResult = folderCategorizer.categorize(input)

            val suggestedLabel = categorization.folderLabel.trim()
            val suggestedId = FolderSlug.normalize(suggestedLabel)

            // Find an existing folder that matches
            val match = FolderSlug.findBestMatch(suggestedLabel, folderRepository.getAllFolders())

            val folder = if (match != null) {
                match
            } else {
                // Create a new folder
                val newFolder = Folder(
                    id = suggestedId,
                    label = suggestedLabel.takeIf { it.isNotBlank() } ?: "Folder",
                    documentCount = 0,
                    description = categorization.reason,
                    color = pickColor(existingFolders),
                    isSeed = false,
                )
                val savedId = folderRepository.saveFolder(newFolder)
                folderRepository.getFolder(savedId) ?: newFolder.copy(id = savedId)
            }

            folder
        }
    }

    private fun pickColor(existingFolders: List<Folder>): Long {
        val used = existingFolders.map { it.color }.toSet()
        repeat(20) {
            val hue = kotlin.random.Random.nextFloat() * 360f
            val sat = 0.65f + kotlin.random.Random.nextFloat() * 0.25f
            val value = 0.55f + kotlin.random.Random.nextFloat() * 0.25f
            val rgb = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
            val argb = 0xFF000000L or (rgb.toLong() and 0x00FFFFFFL)
            if (argb !in used) return argb
        }
        val fallbackRgb = AndroidColor.HSVToColor(floatArrayOf(kotlin.random.Random.nextFloat() * 360f, 0.75f, 0.70f))
        return 0xFF000000L or (fallbackRgb.toLong() and 0x00FFFFFFL)
    }
}
