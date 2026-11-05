package com.chirag.scanapp.presentation.home

import com.chirag.scanapp.core.util.DocumentFormatters
import com.chirag.scanapp.domain.model.Document
import com.chirag.scanapp.presentation.home.model.DocumentUiModel
import com.chirag.scanapp.presentation.theme.TagBlueBg
import com.chirag.scanapp.presentation.theme.TagBlueText
import javax.inject.Inject

/** Pure formatting of domain documents into display models. */
class HomeUiMapper @Inject constructor() {

    fun map(document: Document): DocumentUiModel = DocumentUiModel(
        id = document.id.toString(),
        title = document.title,
        date = DocumentFormatters.formatDateOnly(document.createdAt),
        size = DocumentFormatters.formatSize(document.totalSizeBytes),
        tag = when {
            document.hashtags.isEmpty() -> ""
            document.hashtags.size == 1 -> document.hashtags[0]
            else -> document.hashtags.joinToString(prefix = "#", separator = " #")
        },
        tagColor = TagBlueText,
        tagBg = TagBlueBg,
        thumbnailPath = document.thumbnailPath,
    )

    fun mapAll(documents: List<Document>): List<DocumentUiModel> = documents.map(::map)
}
