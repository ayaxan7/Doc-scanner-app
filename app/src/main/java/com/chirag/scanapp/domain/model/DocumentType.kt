package com.chirag.scanapp.domain.model

/**
 * How a document's contents are stored and presented.
 *
 * [SCANNED] documents are image-page-centric (pagePaths holds rendered page bitmaps).
 * [CSV] documents store a single source text file ([sourcePath]) and render an editable
 * grid instead of an image pager.
 */
enum class DocumentType(val storedValue: Int) {
    SCANNED(0),
    CSV(1);

    companion object {
        fun fromStoredValue(value: Int): DocumentType =
            values().firstOrNull { it.storedValue == value } ?: SCANNED
    }
}
