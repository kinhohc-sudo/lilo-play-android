package com.gbdstudio.liloplay.accessibility.visual

import com.gbdstudio.liloplay.core.text.TextNormalizer
import kotlin.math.abs

class VisualStabilityValidator {
    fun isStable(
        first: VisualDetectionSnapshot,
        second: VisualDetectionSnapshot,
        screenWidth: Int,
        screenHeight: Int
    ): Boolean {
        if (first.packageName != second.packageName) return false
        if (first.windowId != second.windowId) return false
        if (!textsMatch(first.triggerText, second.triggerText)) return false
        if (!textsMatch(first.buttonText, second.buttonText)) return false

        val xTolerance = screenWidth * 0.05f
        val yTolerance = screenHeight * 0.05f

        if (abs(first.buttonBounds.centerX() - second.buttonBounds.centerX()) > xTolerance) return false
        if (abs(first.buttonBounds.centerY() - second.buttonBounds.centerY()) > yTolerance) return false
        if (abs(first.buttonBounds.width() - second.buttonBounds.width()) > xTolerance) return false
        if (abs(first.buttonBounds.height() - second.buttonBounds.height()) > yTolerance) return false

        return true
    }

    private fun textsMatch(first: String, second: String): Boolean {
        val normalizedFirst = TextNormalizer.normalize(first)
        val normalizedSecond = TextNormalizer.normalize(second)
        return normalizedFirst == normalizedSecond ||
            normalizedFirst.contains(normalizedSecond) ||
            normalizedSecond.contains(normalizedFirst)
    }
}
