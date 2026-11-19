package com.chirag.kagzio.domain.repository

import com.chirag.kagzio.domain.model.CategorizeInput
import com.chirag.kagzio.domain.model.FolderCategoryResult

/** Categorizes a document into a folder based on its content. */
interface FolderCategorizer {

    suspend fun categorize(input: CategorizeInput): FolderCategoryResult
}
