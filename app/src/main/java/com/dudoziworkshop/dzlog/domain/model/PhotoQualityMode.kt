package com.dudoziworkshop.dzlog.domain.model

enum class PhotoQualityMode(val v: Int, val label: String) {
    SPEED(0, "속도 우선"),
    BALANCED(1, "균형"),
    QUALITY(2, "화질 우선");

    // Source compression is independent of the final, cropped/annotated JPEG.
    // Retain the original CameraX defaults even with a common shutter strategy.
    val sourceJpegQuality: Int
        get() = when (this) {
            SPEED, BALANCED -> 95
            QUALITY -> 100
        }

    val jpegQuality: Int
        get() = when (this) {
            SPEED -> 88
            BALANCED -> 94
            QUALITY -> 99
        }

    val maxLongEdgePx: Int?
        get() = when (this) {
            SPEED -> 1800
            BALANCED, QUALITY -> null
        }

    companion object {
        fun from(v: Int): PhotoQualityMode = entries.firstOrNull { it.v == v } ?: BALANCED
    }
}
