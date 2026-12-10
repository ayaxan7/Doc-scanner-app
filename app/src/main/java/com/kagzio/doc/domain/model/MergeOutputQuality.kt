package com.kagzio.doc.domain.model

enum class MergeOutputQuality(val label: String, val scale: Float, val maxEdge: Int) {
    LOW("Low", 1f, 1400),
    MEDIUM("Medium", 2f, 2800),
    HIGH("High", 3f, 4200),
}
