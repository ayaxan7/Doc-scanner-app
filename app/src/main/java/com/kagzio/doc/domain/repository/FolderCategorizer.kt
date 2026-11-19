package com.kagzio.doc.domain.repository

import com.kagzio.doc.domain.model.CategorizeInput
import com.kagzio.doc.domain.model.FolderCategoryResult

/** Categorizes a document into a folder based on its content. */
interface FolderCategorizer {

    suspend fun categorize(input: CategorizeInput): FolderCategoryResult
}
