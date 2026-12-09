package com.kagzio.doc.domain.usecase

import com.kagzio.doc.core.dispatchers.AppDispatchers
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
            val match = FolderSlug.findBestMatch(suggestedLabel, existingFolders)

            val folder = if (match != null) {
                match
            } else {
                // Create a new folder
                val newFolder = Folder(
                    id = suggestedId,
                    label = suggestedLabel.takeIf { it.isNotBlank() } ?: "Folder",
                    documentCount = 0,
                    description = categorization.reason,
                    color = pickColor(suggestedId),
                    isSeed = false,
                )
                val savedId = folderRepository.saveFolder(newFolder)
                folderRepository.getFolder(savedId) ?: newFolder.copy(id = savedId)
            }

            folder
        }
    }

    private fun pickColor(folderId: String): Long {
        val colors = listOf(
            0xFF1E40AF, 0xFFDC2626, 0xFF16A34A, 0xFF9333EA,
            0xFFEA580C, 0xFF0891B2, 0xFF7C3AED, 0xFFDB2777,
        )
        return colors[kotlin.math.abs(folderId.hashCode()) % colors.size]
    }
}
