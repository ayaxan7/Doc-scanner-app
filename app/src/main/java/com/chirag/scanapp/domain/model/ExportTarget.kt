package com.chirag.scanapp.domain.model

/** Where a generated PDF should end up. */
enum class ExportTarget {

    /** Saved into the device's public Downloads/ScanApp folder. */

    Downloads,

    /** Written to app storage and shared through the Android share sheet. */

    Share,
}
