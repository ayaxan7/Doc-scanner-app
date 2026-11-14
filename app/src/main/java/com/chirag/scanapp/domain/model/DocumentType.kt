package com.chirag.scanapp.domain.model

/**
 * How a document's contents are stored and presented.
 *
 * [SCANNED] documents are image-page-centric (pagePaths holds rendered page bitmaps).
 * [CSV] documents store a single source text file ([sourcePath]) and render an editable
 * grid instead of an image pager.
 * [XLSX] documents store a single source spreadsheet file ([sourcePath]) and render an
 * editable first-sheet grid instead of an image pager.
 * [DOCX] documents store a single source word-processing file ([sourcePath]) and render
 * page-based previews with image tools instead of an editable grid.
 * [DOC] documents store a legacy Microsoft Word binary file ([sourcePath]) and render
 * page-based previews with image tools instead of an editable grid.
 * [XLS] documents store a legacy Microsoft Excel binary file ([sourcePath]) and render
 * page-based previews with image tools instead of an editable grid.
 */
enum class DocumentType(val storedValue: Int) {
    SCANNED(0),
    CSV(1),
    XLSX(2),
    DOCX(3),
    DOC(4),
    XLS(5);

    companion object {
        fun fromStoredValue(value: Int): DocumentType =
            values().firstOrNull { it.storedValue == value } ?: SCANNED
    }
}
