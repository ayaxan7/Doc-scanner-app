package com.chirag.scanapp.testing

import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.error.AppError
import com.chirag.scanapp.core.time.Clock
import com.chirag.scanapp.domain.model.AnalysedCapture
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.domain.model.DocumentStats
import com.chirag.scanapp.domain.model.ImageSize
import com.chirag.scanapp.domain.model.Quad
import com.chirag.scanapp.domain.repository.DocumentRepository
import com.chirag.scanapp.domain.repository.PageImageProcessor
import com.chirag.scanapp.domain.repository.ScanSessionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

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
    ): Long {
        failSave?.let { throw it }
        savedTitle = title
        savedCreatedAt = createdAt
        savedPagePaths = pagePaths
        return saveDocumentId
    }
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
}

/** Throwing an [AppError] keeps failure mapping deterministic in tests. */
fun storageFailure(): AppError = AppError.Storage
