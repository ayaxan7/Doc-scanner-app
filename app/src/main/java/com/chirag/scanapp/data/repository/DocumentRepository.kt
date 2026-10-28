package com.chirag.scanapp.data.repository

import android.content.Context
import com.chirag.scanapp.data.local.DocumentEntity
import com.chirag.scanapp.data.local.ScanDatabase
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DocumentRepository(context: Context) {

    private val dao = ScanDatabase.getInstance(context).documentDao()

    val documents: Flow<List<DocumentEntity>> = dao.observeDocuments()

    suspend fun saveDocument(pagePaths: List<String>): Long {
        val now = System.currentTimeMillis()
        val title = "Document · " +
            SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(now))
        return dao.insert(
            DocumentEntity(
                title = title,
                createdAt = now,
                pageCount = pagePaths.size,
                pagePaths = pagePaths
            )
        )
    }
}
