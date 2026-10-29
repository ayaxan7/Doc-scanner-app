package com.chirag.scanapp.data.file

import com.chirag.scanapp.domain.repository.PageSizeProvider
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FilePageSizeProvider @Inject constructor() : PageSizeProvider {
    override fun sizeOf(path: String): Long = File(path).length()
}
