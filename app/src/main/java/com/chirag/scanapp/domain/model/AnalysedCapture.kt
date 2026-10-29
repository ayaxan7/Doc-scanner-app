package com.chirag.scanapp.domain.model

/**
 * Result of analysing a raw capture: its intrinsic size plus the best-effort
 * document quad in normalized (0..1) coordinates. A null quad means detection
 * failed and the caller should fall back to a full-frame crop.
 */
data class AnalysedCapture(
    val imageSize: ImageSize,
    val quad: Quad?,
)
