package com.gbdstudio.liloplay.accessibility.visual

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

data class VisualNodeMatchResult(
    val found: Boolean,
    val node: AccessibilityNodeInfo? = null,
    val matchedBounds: RectSnapshot? = null,
    val score: Float = 0f,
    val ambiguous: Boolean = false,
    val reason: String = ""
)
