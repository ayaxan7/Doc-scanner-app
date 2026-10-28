package com.chirag.scanapp.presentation.ui.screens.scan

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chirag.scanapp.data.repository.DocumentRepository
import kotlinx.coroutines.launch
import java.io.File

class ScanViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = DocumentRepository(application)

    /** Paths of finished (cropped + warped) page images, in capture order. */
    var pages: List<String> by mutableStateOf(emptyList())
        private set

    var isFlashOn: Boolean by mutableStateOf(false)
        private set

    /** Session id used to group page files under filesDir/scans/<sessionId>/. */
    private var sessionDir: File? = null

    private fun ensureSessionDir(): File {
        sessionDir?.let { if (it.exists()) return it }
        val dir = File(getApplication<Application>().filesDir, "scans/${System.currentTimeMillis()}")
        dir.mkdirs()
        sessionDir = dir
        return dir
    }

    fun toggleFlash() {
        isFlashOn = !isFlashOn
    }

    fun newPageFile(): File {
        val dir = ensureSessionDir()
        return File(dir, "capture_${System.currentTimeMillis()}.jpg")
    }

    fun newWarpedPageFile(): File {
        val dir = ensureSessionDir()
        return File(dir, "page_${pages.size + 1}_${System.currentTimeMillis()}.jpg")
    }

    fun onPageCropped(warpedPath: String) {
        pages = pages + warpedPath
    }

    fun resetSession() {
        sessionDir?.deleteRecursively()
        sessionDir = null
        pages = emptyList()
        isFlashOn = false
    }

    fun saveSession(onSaved: () -> Unit) {
        val toSave = pages
        if (toSave.isEmpty()) return
        viewModelScope.launch {
            repository.saveDocument(toSave)
            sessionDir?.listFiles()?.forEach { f ->
                if (f.name.startsWith("capture_")) f.delete()
            }
            sessionDir = null
            pages = emptyList()
            isFlashOn = false
            onSaved()
        }
    }
}
