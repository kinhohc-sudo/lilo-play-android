package com.gbdstudio.liloplay.accessibility.visual

import android.graphics.Rect

fun Rect.toSnapshot(): RectSnapshot {
    return RectSnapshot(left, top, right, bottom)
}
