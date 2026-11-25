package com.kagzio.doc.testing

import com.kagzio.doc.core.dispatchers.AppDispatchers
import com.kagzio.doc.core.error.AppError
import com.kagzio.doc.core.time.Clock
import com.kagzio.doc.domain.model.AnalysedCapture
import com.kagzio.doc.domain.model.AnalysisInput
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.domain.model.DocumentAnalysis
import com.kagzio.doc.domain.model.DocumentDetail
import com.kagzio.doc.domain.model.DocumentStats
import com.kagzio.doc.domain.model.ExportedFile
import com.kagzio.doc.domain.model.ExportTarget
import com.kagzio.doc.domain.model.Folder
import com.kagzio.doc.domain.model.ImageSize
import com.kagzio.doc.domain.model.PageFilter
import com.kagzio.doc.domain.model.Quad
import com.kagzio.doc.domain.repository.DocumentAnalyzer
import com.kagzio.doc.domain.repository.DocumentExporter
import com.kagzio.doc.domain.repository.DocumentRepository
import com.kagzio.doc.domain.repository.FolderRepository
import com.kagzio.doc.domain.repository.OcrEngine
import com.kagzio.doc.domain.repository.PageImageEncoder
import com.kagzio.doc.domain.repository.PageImageProcessor
import com.kagzio.doc.domain.repository.ScanSessionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Routes every dispatcher onto the test dispatcher so tests control time. */
class TestDispatchers(dispatcher: CoroutineDispatcher) : AppDispatchers {
    override val io: CoroutineDispatcher = dispatcher
    override val default: CoroutineDispatcher = dispatcher
    override val main: CoroutineDispatcher = dispatcher
}

class FakeClock(private var now: Long = 1_760_000_000_000L) : Clock {
    override fun now(): Long = now

    fun setNow(value: Long) {
        now = value
    }
}

class FakeDocumentRepository : DocumentRepository {

    private val documents = MutableStateFlow<List<Document>>(emptyList())

    var allDocuments: List<Document> = emptyList()
    var searchResults: List<Document> = emptyList()
    var stats: DocumentStats = DocumentStats(0, 0, 0)

    var failObserve: Throwable? = null
    var failGetAll: Throwable? = null
    var failSearch: Throwable? = null
    var failStats: Throwable? = null
    var failSave: Throwable? = null

    var lastSearchQuery: String? = null
    var savedTitle: String? = null
    var savedCreatedAt: Long? = null
    var savedPagePaths: List<String>? = null
    var saveDocumentId: Long = 7L
    var details: Map<Long, DocumentDetail> = emptyMap()
    val analysisUpdates = mutableListOf<Pair<Long, DocumentAnalysis?>>()
    var updatedDocumentId: Long? = null
    var updatedTitle: String? = null
    var updatedPageCount: Int? = null
    var updatedDocumentType: Int? = null
    var updatedSourcePath: String? = null
    var updatedPagePaths: List<String>? = null

    var savedDocumentType: Int? = null
    var savedSourcePath: String? = null
    var savedThumbnailPath: String? = null

    fun emitDocuments(documents: List<Document>) {
        this.documents.value = documents
        allDocuments = documents
    }

    override fun observeDocuments(): Flow<List<Document>> = documents

    override suspend fun getAllDocuments(): List<Document> =
        failGetAll?.let { throw it } ?: allDocuments

    override suspend fun searchDocuments(query: String): List<Document> {
        lastSearchQuery = query
        failSearch?.let { throw it }
        return searchResults
    }

    override suspend fun getDocumentStats(): DocumentStats {
        failStats?.let { throw it }
        return stats
    }

    override suspend fun saveDocument(
        title: String,
        createdAt: Long,
        pagePaths: List<String>,
        documentType: Int,
        sourcePath: String?,
        thumbnailPath: String?,
    ): Long {
        failSave?.let { throw it }
        savedTitle = title
        savedCreatedAt = createdAt
        savedPagePaths = pagePaths
        savedDocumentType = documentType
        savedSourcePath = sourcePath
        savedThumbnailPath = thumbnailPath
        return saveDocumentId
    }

    override suspend fun getDocumentDetail(documentId: Long): DocumentDetail? = details[documentId]

    override suspend fun updateAnalysis(
        documentId: Long,
        analysis: DocumentAnalysis?,
    ) {
        analysisUpdates += documentId to analysis
    }

    override suspend fun updateDocument(
        documentId: Long,
        title: String,
        pageCount: Int,
        pagePaths: List<String>,
        documentType: Int,
        sourcePath: String?,
    ): Int {
        updatedDocumentId = documentId
        updatedTitle = title
        updatedPageCount = pageCount
        updatedPagePaths = pagePaths
        updatedDocumentType = documentType
        updatedSourcePath = sourcePath
        return 1
    }

    override suspend fun updateDocumentPdf(documentId: Long, pdfPath: String): Int = 1

    override suspend fun updateDocumentThumbnail(documentId: Long, thumbnailPath: String?): Int = 1

    override suspend fun updateFolderId(documentId: Long, folderId: String?): Int = 1

    override suspend fun deleteDocument(documentId: Long) {
        updatedDocumentId = documentId
        deletedDocumentId = documentId
    }

    var deletedDocumentId: Long? = null
}

class FakeScanSessionRepository : ScanSessionRepository {

    private val sessionPages = mutableListOf<String>()

    var captureCount = 0
    var committedCount = 0
    var discardedCount = 0
    var failCommit: Throwable? = null
    var failDiscard: Throwable? = null

    override fun newCaptureFile(): String = "/tmp/capture-${captureCount++}.jpg"

    override fun newWarpedPageFile(pageIndex: Int): String = "/tmp/page-$pageIndex.jpg"

    override fun addPage(path: String) {
        sessionPages += path
    }

    override fun pages(): List<String> = sessionPages.toList()

    override suspend fun commitSession() {
        failCommit?.let { throw it }
        committedCount++
    }

    override suspend fun discardSession() {
        failDiscard?.let { throw it }
        discardedCount++
        sessionPages.clear()
    }
}

class FakePageImageProcessor : PageImageProcessor {

    var imageSizeResult: ImageSize? = ImageSize(1000, 2000)
    var detectQuadResult: Quad? = null
    var analyseResult: AnalysedCapture? =
        AnalysedCapture(imageSize = ImageSize(1000, 2000), quad = null)
    var failWarp: Throwable? = null

    val warpedPaths = mutableListOf<String>()
    val analysedPaths = mutableListOf<String>()

    override fun imageSize(sourcePath: String): ImageSize? = imageSizeResult

    override fun detectQuad(sourcePath: String): Quad? = detectQuadResult

    override fun analyse(sourcePath: String): AnalysedCapture? {
        analysedPaths += sourcePath
        return analyseResult
    }

    override fun warp(sourcePath: String, quad: Quad, outputPath: String) {
        failWarp?.let { throw it }
        warpedPaths += outputPath
    }

    var failRotate: Throwable? = null
    val rotatedPaths = mutableListOf<String>()

    override fun rotate(sourcePath: String, degrees: Int, outputPath: String) {
        failRotate?.let { throw it }
        rotatedPaths += outputPath
    }

    var failFlip: Throwable? = null
    val flippedPaths = mutableListOf<String>()

    override fun flipHorizontal(sourcePath: String, outputPath: String) {
        failFlip?.let { throw it }
        flippedPaths += outputPath
    }

    var failTransform: Throwable? = null
    val transformedPaths = mutableListOf<String>()

    override fun transform(sourcePath: String, degrees: Float, zoomScale: Float, outputPath: String) {
        failTransform?.let { throw it }
        transformedPaths += outputPath
    }

    var failBurnSignature: Throwable? = null
    val burnedSignaturePaths = mutableListOf<String>()

    override fun burnTextSignature(
        sourcePath: String,
        text: String,
        normalizedX: Float,
        normalizedY: Float,
        scale: Float,
        degrees: Float,
        outputPath: String,
    ) {
        failBurnSignature?.let { throw it }
        burnedSignaturePaths += outputPath
    }

    override fun burnImageSignature(
        sourcePath: String,
        imagePath: String,
        normalizedX: Float,
        normalizedY: Float,
        scale: Float,
        degrees: Float,
        outputPath: String,
    ) {
        failBurnSignature?.let { throw it }
        burnedSignaturePaths += outputPath
    }

    var failApplyFilter: Throwable? = null
    val filteredPaths = mutableListOf<String>()

    override fun applyFilter(sourcePath: String, filter: PageFilter, outputPath: String) {
        failApplyFilter?.let { throw it }
        filteredPaths += outputPath
    }
}

/** Throwing an [AppError] keeps failure mapping deterministic in tests. */
fun storageFailure(): AppError = AppError.Storage

/** Deterministic OCR: returns a canned string and counts calls. */
class FakeOcrEngine(
    private val text: String = "",
    private val failure: Throwable? = null,
) : OcrEngine {

    var calls = 0
    val paths = mutableListOf<String>()

    override suspend fun extractText(imagePath: String): String {
        calls++
        paths += imagePath
        failure?.let { throw it }
        return text
    }
}

/** Records the inputs it was given and returns a canned analysis. */
class FakeDocumentAnalyzer(
    var result: DocumentAnalysis = DocumentAnalysis.create(
        title = "Invoice October",
        summary = "An invoice for October.",
        keyPoints = listOf("Total is 120"),
        hashtags = listOf("invoice"),
    ),
    var failure: Throwable? = null,
) : DocumentAnalyzer {

    val inputs = mutableListOf<Any>()

    override suspend fun analyse(input: AnalysisInput): DocumentAnalysis {
        inputs += input
        failure?.let { throw it }
        return result
    }
}

class FakeDocumentExporter(
    var exported: ExportedFile = ExportedFile("doc.pdf", "content://exports/doc.pdf"),
    var failure: Throwable? = null,
) : DocumentExporter {

    val calls = mutableListOf<ExportTarget>()
    val titles = mutableListOf<String>()

    override suspend fun exportPdf(
        title: String,
        createdAt: Long,
        pagePaths: List<String>,
        analysis: DocumentAnalysis?,
        target: ExportTarget,
    ): ExportedFile {
        calls += target
        titles += title
        failure?.let { throw it }
        return exported
    }
}

/** Returns canned JPEG bytes and records the pages it was asked to encode. */
class FakePageImageEncoder(
    private val bytes: ByteArray? = byteArrayOf(1, 2, 3),
) : PageImageEncoder {

    val calls = mutableListOf<Pair<String, Int>>()

    override fun encodeJpeg(imagePath: String, maxDimension: Int): ByteArray? {
        calls += imagePath to maxDimension
        return bytes
    }
}

/** Fake folder repository for testing folder-related use cases and view models. */
class FakeFolderRepository : FolderRepository {

    private val _folders = MutableStateFlow<List<Folder>>(emptyList())
    val folders: List<Folder>
        get() = _folders.value
    var folderDocuments: Map<String, List<Document>> = emptyMap()
    var failObserve: Throwable? = null
    var failGetAll: Throwable? = null
    var failSave: Throwable? = null
    var failAssign: Throwable? = null
    var savedFolders: MutableList<Folder> = mutableListOf()
    var assignedDocumentId: Long? = null
    var assignedFolderId: String? = null

    fun emitFolders(folders: List<Folder>) {
        _folders.value = folders
    }

    override fun observeFolders(): kotlinx.coroutines.flow.Flow<List<Folder>> =
        _folders.asStateFlow()

    override suspend fun getAllFolders(): List<Folder> =
        failGetAll?.let { throw it } ?: folders

    override suspend fun getFolder(id: String): Folder? =
        folders.find { it.id == id }

    override suspend fun saveFolder(folder: Folder): String {
        failSave?.let { throw it }
        savedFolders += folder
        return folder.id
    }

    override suspend fun deleteFolder(id: String): Int = 1

    override suspend fun assignDocumentToFolder(documentId: Long, folderId: String?): Int {
        failAssign?.let { throw it }
        assignedDocumentId = documentId
        assignedFolderId = folderId
        return 1
    }

    override suspend fun getDocumentsInFolder(folderId: String): List<Document> =
        folderDocuments[folderId] ?: emptyList()

    override suspend fun ensureSeedFoldersExist() {
        val existing = folders.map { it.id }.toSet()
        com.kagzio.doc.domain.model.SeedFolders.categories.forEach { category ->
            if (category.id !in existing) {
                savedFolders += com.kagzio.doc.domain.model.Folder(
                    id = category.id,
                    label = category.label,
                    documentCount = 0,
                    description = category.description,
                    color = category.color,
                    isSeed = true,
                )
            }
        }
    }

    var touchedFolderTimestamps: MutableMap<String, Long> = mutableMapOf()

    override suspend fun touchFolderTimestamp(folderId: String, timestamp: Long) {
        touchedFolderTimestamps[folderId] = timestamp
        _folders.value = _folders.value.map { folder ->
            if (folder.id == folderId) folder.copy(lastUpdatedAt = timestamp) else folder
        }
    }

    override suspend fun deleteEmptySeedFolders() {
        _folders.value = _folders.value.filterNot { it.isSeed && it.documentCount == 0 }
    }
}

class FakeRecentSearchRepository : com.kagzio.doc.domain.repository.RecentSearchRepository {
    private val recents = MutableStateFlow<List<com.kagzio.doc.domain.repository.RecentSearch>>(emptyList())
    val recorded = mutableListOf<Pair<Long, String>>()

    override fun observeRecentSearches(): Flow<List<com.kagzio.doc.domain.repository.RecentSearch>> = recents

    fun emitRecents(list: List<com.kagzio.doc.domain.repository.RecentSearch>) {
        recents.value = list
    }

    override suspend fun recordSearchOpen(documentId: Long, title: String) {
        recorded.add(documentId to title)
        val updated = listOf(com.kagzio.doc.domain.repository.RecentSearch(documentId, title, System.currentTimeMillis())) +
            recents.value.filterNot { it.documentId == documentId }
        recents.value = updated
    }

    override suspend fun removeRecentSearch(documentId: Long) {
        recents.value = recents.value.filterNot { it.documentId == documentId }
    }

    override suspend fun clearAll() {
        recents.value = emptyList()
    }
}

/** Returns a canned exported file without touching Android/FileProvider. */
class FakeShareDocumentUseCase(
    private val result: com.kagzio.doc.core.result.AppResult<com.kagzio.doc.domain.model.ExportedFile> =
        com.kagzio.doc.core.result.AppResult.Success(
            com.kagzio.doc.domain.model.ExportedFile("doc.pdf", "content://exports/doc.pdf")
        ),
) : com.kagzio.doc.domain.usecase.ShareDocumentUseCase() {
    var lastDocumentId: Long? = null
    override suspend fun invoke(documentId: Long): com.kagzio.doc.core.result.AppResult<com.kagzio.doc.domain.model.ExportedFile> {
        lastDocumentId = documentId
        return result
    }
}
