package com.gbdstudio.liloplay.accessibility.visual

import org.junit.Assert.*
import org.junit.Test

class VisualStabilityValidatorTest {

    private val validator = VisualStabilityValidator()

    @Test
    fun testStabilityWithSameData() {
        val snap = VisualDetectionSnapshot(
            packageName = "com.netflix.mediaclient",
            windowId = 1,
            triggerText = "Are you still watching?",
            buttonText = "CONTINUE",
            buttonBounds = RectSnapshot(100, 100, 300, 200),
            timestamp = 1000L,
            confidence = 1.0f
        )
        
        assertTrue(validator.isStable(snap, snap, 1080, 1920))
    }

    @Test
    fun testInstabilityWithDifferentPackage() {
        val snap1 = VisualDetectionSnapshot(
            packageName = "com.netflix.mediaclient",
            windowId = 1,
            triggerText = "Are you still watching?",
            buttonText = "CONTINUE",
            buttonBounds = RectSnapshot(100, 100, 300, 200),
            timestamp = 1000L,
            confidence = 1.0f
        )
        val snap2 = snap1.copy(packageName = "com.google.android.youtube")
        
        assertFalse(validator.isStable(snap1, snap2, 1080, 1920))
    }

    @Test
    fun testStabilityWithSmallDrift() {
        val snap1 = VisualDetectionSnapshot(
            packageName = "com.netflix.mediaclient",
            windowId = 1,
            triggerText = "Are you still watching?",
            buttonText = "CONTINUE",
            buttonBounds = RectSnapshot(100, 100, 300, 200),
            timestamp = 1000L,
            confidence = 1.0f
        )
        // 10 pixels drift on 1080 width is < 1%
        val snap2 = snap1.copy(buttonBounds = RectSnapshot(110, 100, 310, 200))
        
        assertTrue(validator.isStable(snap1, snap2, 1080, 1920))
    }

    @Test
    fun testInstabilityWithLargeDrift() {
        val snap1 = VisualDetectionSnapshot(
            packageName = "com.netflix.mediaclient",
            windowId = 1,
            triggerText = "Are you still watching?",
            buttonText = "CONTINUE",
            buttonBounds = RectSnapshot(100, 100, 300, 200),
            timestamp = 1000L,
            confidence = 1.0f
        )
        // 200 pixels drift is ~18% of width
        val snap2 = snap1.copy(buttonBounds = RectSnapshot(300, 100, 500, 200))
        
        assertFalse(validator.isStable(snap1, snap2, 1080, 1920))
    }
}
