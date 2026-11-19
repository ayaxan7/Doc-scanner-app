package com.chirag.kagzio.domain.repository

/** Resolves the on-disk size of a stored page image. */
fun interface PageSizeProvider {
    fun sizeOf(path: String): Long
}
