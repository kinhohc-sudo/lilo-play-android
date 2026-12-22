package com.gbdstudio.liloplay.core.model

data class UiNodeSnapshot(
    val text: String? = null,
    val contentDescription: String? = null,
    val resourceName: String? = null,
    val className: String? = null,
    val isClickable: Boolean = false,
    val boundsInScreen: RectSnapshot = RectSnapshot(0, 0, 0, 0),
    val children: List<UiNodeSnapshot> = emptyList(),
    val packageName: String? = null
)

data class RectSnapshot(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
)
