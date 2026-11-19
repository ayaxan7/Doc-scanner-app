package com.kagzio.doc.data.file

import com.kagzio.doc.domain.repository.PageSizeProvider
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FilePageSizeProvider @Inject constructor() : PageSizeProvider {
    override fun sizeOf(path: String): Long = File(path).length()
}
