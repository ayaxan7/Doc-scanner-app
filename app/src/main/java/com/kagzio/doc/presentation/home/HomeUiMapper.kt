package com.kagzio.doc.presentation.home

import com.kagzio.doc.core.util.DocumentFormatters
import com.kagzio.doc.domain.model.Document
import com.kagzio.doc.presentation.home.model.DocumentUiModel
import com.kagzio.doc.presentation.theme.TagBlueBg
import com.kagzio.doc.presentation.theme.TagBlueText
import java.util.Locale
import javax.inject.Inject

/** Pure formatting of domain documents into display models. */
class HomeUiMapper @Inject constructor() {

    fun map(document: Document): DocumentUiModel = DocumentUiModel(
        id = document.id.toString(),
        title = document.title,
        date = DocumentFormatters.formatDateOnly(document.createdAt),
        size = DocumentFormatters.formatSize(document.totalSizeBytes),
        tag = document.hashtags
            .let { tags ->
                if (tags.firstOrNull()?.equals("image", ignoreCase = true) == true) {
                    tags.getOrNull(1)
                } else {
                    tags.firstOrNull()
                }
            }
            ?.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
            } ?: "",
        tagColor = TagBlueText,
        tagBg = TagBlueBg,
        thumbnailPath = document.thumbnailPath,
        documentType = document.documentType,
        createdAt = document.createdAt,
        isFavourite = document.isFavourite,
    )

    fun mapAll(documents: List<Document>): List<DocumentUiModel> = documents.map(::map)
}
