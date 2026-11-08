package com.chirag.scanapp.domain.model

/**
 * Image filters that can be applied to scanned document pages.
 *
 * Each entry carries a user-visible [label] shown beneath the preview thumbnail.
 */
enum class PageFilter(val label: String) {
    ORIGINAL("Original"),
    VIBRANT("Vibrant"),
    SOFT_TONE("Soft Tone"),
    SHARP("Sharp"),
}

