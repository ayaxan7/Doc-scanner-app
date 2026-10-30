package com.chirag.scanapp.presentation.navigation

/** Central registry of navigation routes. */
object Routes {

    const val HOME = "home"
    const val SEARCH = "search"
    const val FOLDERS = "folders"
    const val PROFILE = "profile"

    const val SCAN_GRAPH = "scan_graph"
    const val CAMERA = "camera"
    const val CROP = "crop/{imagePath}"
    const val FOLDER_DETAIL = "folder/{folderId}"

    /** Analysis + edit/summary review for one saved document. */
    const val DOCUMENT = "document/{documentId}"

    const val ARG_IMAGE_PATH = "imagePath"
    const val ARG_FOLDER_ID = "folderId"
    const val ARG_DOCUMENT_ID = "documentId"

    /** The capture path is already URL encoded by the camera screen. */
    fun crop(encodedImagePath: String): String = "crop/$encodedImagePath"

    fun folderDetail(folderId: String): String = "folder/$folderId"

    fun document(documentId: Long): String = "document/$documentId"

    /** Bottom navigation tab routes, in bar order. */
    val tabs: List<String> = listOf(HOME, SEARCH, FOLDERS, PROFILE)

    /** Maps a destination route onto the highlighted bottom nav index. */
    fun navIndexFor(route: String?): Int = when {
        route == null || route == HOME -> 0
        route == SEARCH -> 1
        route == FOLDERS || route.startsWith("folder/") -> 2
        route == PROFILE -> 3
        else -> 0
    }
}
