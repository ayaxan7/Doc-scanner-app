package com.chirag.scanapp.data.file

import android.content.Context
import com.chirag.scanapp.core.dispatchers.AppDispatchers
import com.chirag.scanapp.core.time.Clock
import com.chirag.scanapp.domain.repository.ScanSessionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

@Singleton
class FileScanSessionRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock,
    private val dispatchers: AppDispatchers,
) : ScanSessionRepository {

    private var sessionDir: File? = null
    private val recordedPages = mutableListOf<String>()

    private fun ensureSessionDir(): File {
        sessionDir?.let { if (it.exists()) return it }
        val dir = File(context.filesDir, "scans/${clock.now()}")
        dir.mkdirs()
        sessionDir = dir
        return dir
    }

    override fun newCaptureFile(): String =
        File(ensureSessionDir(), "capture_${clock.now()}.jpg").absolutePath

    override fun newWarpedPageFile(pageIndex: Int): String =
        File(ensureSessionDir(), "page_${pageIndex}_${clock.now()}.jpg").absolutePath

    override fun addPage(path: String) {
        recordedPages += path
    }

    override fun pages(): List<String> = recordedPages.toList()

    override suspend fun commitSession(): Unit = withContext(dispatchers.io) {
        sessionDir?.listFiles()?.forEach { file ->
            if (file.name.startsWith(CAPTURE_PREFIX)) file.delete()
        }
        sessionDir = null
        recordedPages.clear()
    }

    override suspend fun discardSession(): Unit = withContext(dispatchers.io) {
        sessionDir?.deleteRecursively()
        sessionDir = null
        recordedPages.clear()
    }

    private companion object {
        const val CAPTURE_PREFIX = "capture_"
    }
}
