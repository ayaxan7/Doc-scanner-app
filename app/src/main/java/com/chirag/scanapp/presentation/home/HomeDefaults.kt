package com.chirag.scanapp.presentation.home

import com.chirag.scanapp.R
import com.chirag.scanapp.presentation.home.model.DocumentUiModel
import com.chirag.scanapp.presentation.home.model.ToolItem
import com.chirag.scanapp.presentation.theme.TagBlueBg
import com.chirag.scanapp.presentation.theme.TagBlueText
import com.chirag.scanapp.presentation.theme.TagYellowBg
import com.chirag.scanapp.presentation.theme.TagYellowText

/**
 * Static content shown by the home screen: the tool grid and the placeholder
 * cards used before the user has scanned anything.
 */
object HomeDefaults {

    val tools: List<ToolItem> = listOf(
        ToolItem("Scan", R.drawable.ic_scan),
        ToolItem("Upload", R.drawable.ic_upload),
        ToolItem("Split", R.drawable.ic_split),
        ToolItem("Merge Pdf", R.drawable.ic_merge),
        ToolItem("Compress Doc", R.drawable.ic_compress),
        ToolItem("Convert Files", R.drawable.ic_convert_files),
    )

//    val sampleDocuments: List<DocumentUiModel> = listOf(
//        DocumentUiModel(
//            id = "1",
//            title = "Starbucks Seattle",
//            date = "May 12, 2024",
//            size = "2.4 MB",
//            tag = "Bill",
//            tagColor = TagBlueText,
//            tagBg = TagBlueBg,
//        ),
//        DocumentUiModel(
//            id = "2",
//            title = "Passport Scan",
//            date = "May 12, 2024",
//            size = "2.4 MB",
//            tag = "Docs",
//            tagColor = TagYellowText,
//            tagBg = TagYellowBg,
//        ),
//        DocumentUiModel(
//            id = "3",
//            title = "Passport Scan",
//            date = "May 12, 2024",
//            size = "2.4 MB",
//            tag = "Docs",
//            tagColor = TagYellowText,
//            tagBg = TagYellowBg,
//        ),
//    )

    val favoriteDocuments: List<DocumentUiModel> = listOf(
        DocumentUiModel(
            id = "4",
            title = "Passport Scan",
            date = "May 12, 2024",
            size = "2.4 MB",
            tag = "Docs",
            tagColor = TagYellowText,
            tagBg = TagYellowBg,
        ),
    )
}
