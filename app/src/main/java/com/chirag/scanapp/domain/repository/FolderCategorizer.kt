package com.chirag.scanapp.domain.repository

import com.chirag.scanapp.domain.model.CategorizeInput
import com.chirag.scanapp.domain.model.FolderCategoryResult

/** Categorizes a document into a folder based on its content. */
interface FolderCategorizer {

    suspend fun categorize(input: CategorizeInput): FolderCategoryResult
}
