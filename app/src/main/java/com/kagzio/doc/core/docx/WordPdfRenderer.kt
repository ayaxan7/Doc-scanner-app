package com.kagzio.doc.core.docx

import android.content.Context
import com.aspose.words.Document
import com.aspose.words.License
import com.aspose.words.SaveFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WordPdfRenderer @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun render(source: File): String = withContext(Dispatchers.IO) {
        // Optional licensed asset; absent assets deliberately leave SDK evaluation restrictions intact.
        if (context.assets.list("").orEmpty().contains("Aspose.Words.lic")) {
            context.assets.open("Aspose.Words.lic").use { License().setLicense(it) }
        }
        val destination = File.createTempFile("word_preview_", ".pdf", context.cacheDir)
        try {
            Document(source.absolutePath).save(destination.absolutePath, SaveFormat.PDF)
            destination.absolutePath
        } catch (e: Exception) {
            destination.delete()
            throw e
        }
    }
}
