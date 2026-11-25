package com.kagzio.doc.domain.usecase

import android.content.Context
import androidx.core.content.FileProvider
import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.core.result.AppResult
import com.kagzio.doc.core.result.resultOf
import com.kagzio.doc.core.util.appendKagzioToFileName
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.repository.DocumentRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject

open class ShareDocumentUseCase protected constructor() {

    @Inject
    constructor(
        documentRepository: DocumentRepository,
        exportDocumentPdf: ExportDocumentPdfUseCase,
        @ApplicationContext context: Context,
    ) : this() {
        this.documentRepository = documentRepository
        this.exportDocumentPdf = exportDocumentPdf
        this.context = context
    }

    protected var documentRepository: DocumentRepository? = null
    protected var exportDocumentPdf: ExportDocumentPdfUseCase? = null
    protected var context: Context? = null

    open suspend operator fun invoke(documentId: Long): AppResult<ExportedFile> {
        val repo = documentRepository ?: return AppResult.Failure(AppError.NotFound)
        val detail = repo.getDocumentDetail(documentId)
            ?: return AppResult.Failure(AppError.NotFound)

        if (detail.documentType == DocumentType.CSV && detail.sourcePath != null) {
            return shareFileSource(detail, ".csv")
        }
        if (detail.documentType == DocumentType.XLSX && detail.sourcePath != null) {
            return shareFileSource(detail, ".xlsx")
        }
        if (detail.documentType == DocumentType.DOCX && detail.sourcePath != null) {
            return shareFileSource(detail, ".docx")
        }
        if (detail.documentType == DocumentType.DOC && detail.sourcePath != null) {
            return shareFileSource(detail, ".doc")
        }
        if (detail.documentType == DocumentType.XLS && detail.sourcePath != null) {
            return shareFileSource(detail, ".xls")
        }
        val exporter = exportDocumentPdf ?: return AppResult.Failure(AppError.NotFound)
        return exporter(detail, null, ExportTarget.Share)
    }

    private suspend fun shareFileSource(detail: DocumentDetail, extension: String): AppResult<ExportedFile> = resultOf {
        val ctx = context ?: throw IllegalStateException("Missing context")
        val source = File(detail.sourcePath ?: throw IllegalStateException("Missing source path"))
        require(source.exists()) { "Source file not found" }
        val baseTitle = detail.title.ifBlank { "document" }.replace(Regex("[^A-Za-z0-9 _-]"), "_")
        val fileName = appendKagzioToFileName(baseTitle, extension)
        val target = File(ctx.cacheDir, "exports/share_${System.currentTimeMillis()}$extension").apply {
            parentFile?.mkdirs()
        }
        source.inputStream().use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", target).toString()
        ExportedFile(fileName, uri)
    }
}
