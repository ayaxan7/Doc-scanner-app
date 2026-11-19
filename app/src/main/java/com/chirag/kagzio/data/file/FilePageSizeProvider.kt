package com.chirag.kagzio.data.file

import com.chirag.kagzio.domain.repository.PageSizeProvider
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FilePageSizeProvider @Inject constructor() : PageSizeProvider {
    override fun sizeOf(path: String): Long = File(path).length()
}
