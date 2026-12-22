package com.gbdstudio.liloplay.accessibility.visual

data class RectSnapshot(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    fun centerX(): Int = left + (right - left) / 2
    fun centerY(): Int = top + (bottom - top) / 2
    fun width(): Int = right - left
    fun height(): Int = bottom - top
}
