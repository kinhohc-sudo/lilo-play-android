package com.gbdstudio.liloplay.accessibility.visual

import android.graphics.Rect

data class VisualDetectionSnapshot(
    val packageName: String,
    val windowId: Int?,
    val triggerText: String,
    val buttonText: String,
    val buttonBounds: RectSnapshot,
    val timestamp: Long,
    val confidence: Float
)
