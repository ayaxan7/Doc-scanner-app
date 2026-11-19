package com.chirag.kagzio.domain.model

/** A PDF that was written to disk, addressable by [uri] for sharing. */
data class ExportedFile(
    val fileName: String,
    val uri: String,
)
