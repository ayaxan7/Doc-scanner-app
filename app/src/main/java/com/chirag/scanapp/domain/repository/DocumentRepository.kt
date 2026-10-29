package com.chirag.scanapp.domain.repository

import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.model.DocumentStats
import kotlinx.coroutines.flow.Flow

interface DocumentRepository {

    fun observeDocuments(): Flow<List<Document>>

    suspend fun getAllDocuments(): List<Document>

    suspend fun searchDocuments(query: String): List<Document>

    suspend fun getDocumentStats(): DocumentStats

    suspend fun saveDocument(title: String, createdAt: Long, pagePaths: List<String>): Long
}
