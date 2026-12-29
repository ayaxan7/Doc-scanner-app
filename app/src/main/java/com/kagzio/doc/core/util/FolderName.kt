package com.kagzio.doc.core.util

import java.util.Locale

object FolderName {
    fun key(name: String): String = name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
}
