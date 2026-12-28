package com.kagzio.doc.presentation.navigation

/**
 * Central registry of navigation routes as a sealed class.
 *
 * Each route knows its own path string for Navigation Compose.
 * Parameterized routes carry their arguments as typed properties,
 * eliminating magic string concatenation.
 *
 * [ARG_*] constants remain as package-level const vals because they
 * are used as string keys for navArgument() / getLong() / getString().
 */

/** Argument keys used in navArgument() and SavedStateHandle. */
const val ARG_IMAGE_PATH = "imagePath"
const val ARG_FOLDER_ID = "folderId"
const val ARG_DOCUMENT_ID = "documentId"
const val ARG_PREVIEW_MODE = "previewMode"

sealed class Routes {

    abstract val path: String
    abstract val template: String

    // ── Bottom navigation tabs ─────────────────────────────────────
    object Home : Routes() {
        override val path = "home"
        override val template = "home"
    }
    object Auth : Routes() {
        override val path = "auth"
        override val template = "auth"
    }
    object Splash : Routes() {
        override val path = "splash"
        override val template = "splash"
    }
    object Search : Routes() {
        override val path = "search"
        override val template = "search"
    }
    object Folders : Routes() {
        override val path = "folders"
        override val template = "folders"
    }
    object Profile : Routes() {
        override val path = "profile"
        override val template = "profile"
    }

    // ── Parameterized destinations ────────────────────────────────
    data class Crop(val imagePath: String) : Routes() {
        override val path = "crop/$imagePath"
        override val template = "crop/{imagePath}"
    }
    data class FolderDetail(val folderId: String) : Routes() {
        override val path = "folder/$folderId"
        override val template = "folder/{folderId}"
    }
    data class Document(val documentId: Long, val previewMode: Boolean = false) : Routes() {
        override val path = "document/$documentId?previewMode=$previewMode"
        override val template = "document/{documentId}?previewMode={previewMode}"
    }

    // ── Static non-tab destinations ──────────────────────────────
    object MergePdf : Routes() {
        override val path = "merge_pdf"
        override val template = "merge_pdf"
    }
    object CompressDoc : Routes() {
        override val path = "compress_doc"
        override val template = "compress_doc"
    }
    object ConvertFiles : Routes() {
        override val path = "convert_files"
        override val template = "convert_files"
    }
    object SplitFile : Routes() {
        override val path = "split_file"
        override val template = "split_file"
    }
    object Ocr : Routes() {
        override val path = "ocr"
        override val template = "ocr"
    }
    object AiChat : Routes() {
        override val path = "ai_chat"
        override val template = "ai_chat"
    }
    object AiTools : Routes() {
        override val path = "ai_tools"
        override val template = "ai_tools"
    }
    object ExtractForm : Routes() {
        override val path = "extract_form"
        override val template = "extract_form"
    }
    object ExtractTable : Routes() {
        override val path = "extract_table"
        override val template = "extract_table"
    }
    object SignatureComparison : Routes() {
        override val path = "signature_comparison"
        override val template = "signature_comparison"
    }
    object AboutApp : Routes() {
        override val path = "about_app"
        override val template = "about_app"
    }
    object ThirdPartyLicenses : Routes() {
        override val path = "third_party_licenses"
        override val template = "third_party_licenses"
    }
    object Trash : Routes() {
        override val path = "trash"
        override val template = "trash"
    }
    object Settings : Routes() {
        override val path = "settings"
        override val template = "settings"
    }
    object Subscription : Routes() {
        override val path = "subscription"
        override val template = "subscription"
    }
    object HelpSupport : Routes() {
        override val path = "help_support"
        override val template = "help_support"
    }
    object Docs : Routes() {
        override val path = "docs"
        override val template = "docs"
    }
    data class ToolDocs(val toolId: String, val fromTool: Boolean = false) : Routes() {
        override val path = "docs/$toolId?fromTool=$fromTool"
        override val template = "docs/{toolId}?fromTool={fromTool}"
    }
    object PrivacyPolicy : Routes() {
        override val path = "privacy_policy"
        override val template = "privacy_policy"
    }
    object TermsAndConditions : Routes() {
        override val path = "terms_and_conditions"
        override val template = "terms_and_conditions"
    }

    // ── Scan graph destinations ────────────────────────────────────
    object ScanGraph : Routes() {
        override val path = "scan_graph"
        override val template = "scan_graph"
    }
    object Camera : Routes() {
        override val path = "camera"
        override val template = "camera"
    }

    // ── Helpers ────────────────────────────────────────────────────

    companion object {

        /** Bottom navigation tab routes, in bar order. */
        val tabs: List<Routes> = listOf(Home, Search, Folders, Profile)

        /** Maps a [Routes] to the highlighted bottom nav index. */
        fun navIndexFor(route: Routes?): Int = when (route) {
            null, Home -> 0
            Search -> 1
            Folders -> 2
            Profile -> 3
            else -> 0
        }

        /**
         * Parses a navigation path string back into a [Routes].
         * Used to match the current back stack entry's route against known types.
         */
        fun fromString(path: String?): Routes? = when (path) {
            "splash" -> Splash
            "auth" -> Auth
            "home" -> Home
            "search" -> Search
            "folders" -> Folders
            "profile" -> Profile
            "merge_pdf" -> MergePdf
            "compress_doc" -> CompressDoc
            "scan_graph" -> ScanGraph
            "camera" -> Camera
            "help_support" -> HelpSupport
            "docs" -> Docs
            "subscription" -> Subscription
            else -> {
                path?.let { p ->
                    if (p.startsWith("crop/")) Crop(p.removePrefix("crop/"))
                    else if (p.startsWith("folder/")) FolderDetail(p.removePrefix("folder/"))
                    else if (p.startsWith("document/")) {
                        val withoutPrefix = p.removePrefix("document/")
                        val docIdStr = withoutPrefix.substringBefore("?")
                        val preview = withoutPrefix.substringAfter("previewMode=", "").substringBefore("&").toBooleanStrictOrNull() ?: false
                        docIdStr.toLongOrNull()?.let { Document(it, preview) }
                    } else null
                } ?: null
            }
        }
    }
}
