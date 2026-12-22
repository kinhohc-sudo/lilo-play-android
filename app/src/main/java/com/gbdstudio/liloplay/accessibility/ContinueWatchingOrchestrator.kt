package com.gbdstudio.liloplay.accessibility

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.gbdstudio.liloplay.accessibility.gesture.AccessibilityGestureExecutor
import com.gbdstudio.liloplay.accessibility.screenshot.AccessibilityScreenshotProvider
import com.gbdstudio.liloplay.accessibility.visual.VisualDetectionSnapshot
import com.gbdstudio.liloplay.accessibility.visual.VisualNodeMatchResult
import com.gbdstudio.liloplay.accessibility.visual.VisualNodeMatcher
import com.gbdstudio.liloplay.accessibility.visual.VisualPromptDetector
import com.gbdstudio.liloplay.accessibility.visual.VisualStabilityValidator
import com.gbdstudio.liloplay.core.model.DetectionResult
import com.gbdstudio.liloplay.core.model.PointSnapshot
import com.gbdstudio.liloplay.core.rules.ContinueWatchingRuleEngine
import com.gbdstudio.liloplay.core.rules.PromptRules
import kotlinx.coroutines.delay

class ContinueWatchingOrchestrator(
    private val service: AccessibilityService,
    private val ruleEngine: ContinueWatchingRuleEngine
) {
    private val TAG = "LiloOrchestrator"
    
    // OCR is intentionally lazy. Android TV/Netflix uses the structural path
    // and must not load ML Kit or allocate screenshots during normal playback.
    private val screenshotProvider by lazy { AccessibilityScreenshotProvider(service) }
    private val visualDetectorDelegate = lazy { VisualPromptDetector() }
    private val visualDetector by visualDetectorDelegate
    private val visualMatcher by lazy { VisualNodeMatcher() }
    private val stabilityValidator by lazy { VisualStabilityValidator() }

    enum class DetectionPath {
        PATH1_NODE,
        PATH2A_VISUAL_NODE,
        PATH2B_GESTURE,
        PATH3_MEDIA_PLAY
    }

    suspend fun process(root: AccessibilityNodeInfo, packageName: String, windowId: Int): OrchestrationResult {
        // Netflix for Android TV renders its interrupter inside a DRM-protected
        // Gibbon surface: no text, button or screenshot is exposed. On the
        // Philco build the interrupter has a stable, observed structure:
        // playerContainer becomes child 0 and gibbon becomes child 1. During
        // normal playback their order is reversed. MEDIA_PLAY resumes the
        // prompt without toggling an already-playing video.
        if (packageName == "com.netflix.ninja" && hasNetflixTvInterrupterStructure(root)) {
            Log.i(TAG, "NETFLIX_NINJA_INTERRUPTER_STRUCTURE")
            return OrchestrationResult(
                path = DetectionPath.PATH3_MEDIA_PLAY,
                detection = DetectionResult(true),
                canExecuteAction = true,
                reason = "NETFLIX_NINJA_MEDIA_PLAY"
            )
        }
        // Netflix TV renders inside a DRM-protected Gibbon surface. When the
        // interrupter structure is absent, a screenshot/OCR pass can only
        // produce a black frame while consuming several MB every watchdog
        // cycle. The structural detector above is the only safe TV path.
        if (packageName == "com.netflix.ninja") {
            return OrchestrationResult(
                path = DetectionPath.PATH1_NODE,
                detection = DetectionResult(false),
                reason = "NETFLIX_NINJA_NORMAL_PLAYBACK"
            )
        }
        // Netflix exposes a stable Compose test tag even though ACTION_CLICK on
        // its wrapper may be acknowledged without activating the control.
        if (packageName == "com.netflix.mediaclient") {
            findNodeByResourceSuffix(root, "interrupterContinueWatchingButtonTestTag")?.let { button ->
                val bounds = Rect()
                button.getBoundsInScreen(bounds)
                if (!bounds.isEmpty) {
                    Log.d(TAG, "NETFLIX_CONTINUE_FOUND bounds=$bounds")
                    return OrchestrationResult(
                        path = DetectionPath.PATH2B_GESTURE,
                        detection = DetectionResult(true),
                        screenPoint = PointSnapshot(bounds.centerX(), bounds.centerY()),
                        canExecuteAction = true,
                        reason = "NETFLIX_STABLE_CONTINUE_TAG"
                    )
                }
            }
        }
        // --- PATH 1: Accessibility Node Detection (Priority) ---
        val snapshot = AccessibilityTreeReader.readTree(root) 
            ?: return OrchestrationResult(DetectionPath.PATH1_NODE, DetectionResult(false))
            
        val result = ruleEngine.analyze(snapshot)

        if (result.isMatch && result.candidate != null) {
            val node = findNodeBySnapshot(root, result.candidate.text ?: "")
            if (node != null) {
                Log.d(TAG, "PATH1_NODE_FOUND")
                return OrchestrationResult(
                    path = DetectionPath.PATH1_NODE,
                    detection = result,
                    nodeToClick = node
                )
            }
        }

        // Compose em alguns firmwares Android 7 expõe os textos na árvore
        // viva, mas perde a identidade dos nós durante a conversão para o
        // snapshot. Mantemos a mesma dupla confirmação (gatilho + botão) e
        // retornamos o nó real, sem coordenada fixa e sem ampliar a allowlist.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            val triggerPresent = PromptRules.TRIGGER_PHRASES.any { phrase ->
                root.findAccessibilityNodeInfosByText(phrase).isNotEmpty()
            }
            if (triggerPresent) {
                val liveButton = PromptRules.ALLOWED_BUTTON_TEXTS.asSequence()
                    .flatMap { text -> root.findAccessibilityNodeInfosByText(text).asSequence() }
                    .firstOrNull()
                if (liveButton != null) {
                    Log.i(TAG, "LEGACY_LIVE_NODE_FOUND text=${liveButton.text}")
                    return OrchestrationResult(
                        path = DetectionPath.PATH1_NODE,
                        detection = DetectionResult(true, reason = "LEGACY_TRIGGER_AND_BUTTON"),
                        nodeToClick = liveButton,
                        canExecuteAction = true,
                        reason = "LEGACY_LIVE_NODE"
                    )
                }
            }
        }

        // --- PATH 2: Visual Fallback (Screenshot + ML Kit OCR) ---
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // 1st Read
            val screenshot1 = screenshotProvider.takeScreenshot()
                ?: return OrchestrationResult(DetectionPath.PATH1_NODE, DetectionResult(false))
            try {
                val snap1 = visualDetector.detectTriggerAndButton(screenshot1)
                    ?.copy(packageName = packageName, windowId = windowId)
                    ?: return OrchestrationResult(DetectionPath.PATH1_NODE, DetectionResult(false))

                Log.d(TAG, "VISUAL_FIRST_READ")

                // Wait for stability
                delay((700..1200).random().toLong())

                // 2nd Read
                val screenshot2 = screenshotProvider.takeScreenshot()
                    ?: return OrchestrationResult(DetectionPath.PATH1_NODE, DetectionResult(false))
                try {
                    val snap2 = visualDetector.detectTriggerAndButton(screenshot2)
                        ?.copy(packageName = packageName, windowId = windowId)
                        ?: return OrchestrationResult(DetectionPath.PATH1_NODE, DetectionResult(false))
            
                    Log.d(TAG, "VISUAL_SECOND_READ")

                    val metrics = service.resources.displayMetrics
                    if (!stabilityValidator.isStable(snap1, snap2, metrics.widthPixels, metrics.heightPixels)) {
                        Log.d(TAG, "VISUAL_UNSTABLE")
                        return OrchestrationResult(DetectionPath.PATH1_NODE, DetectionResult(false), reason = "VISUAL_UNSTABLE")
                    }
                    Log.d(TAG, "VISUAL_STABLE")

            // --- PATH 2A: Match OCR bounds to Accessibility Node ---
                    val matchResult = visualMatcher.findNodeAtBounds(
                        root = root,
                        targetBounds = snap2.buttonBounds,
                        targetText = snap2.buttonText,
                        screenWidth = metrics.widthPixels,
                        screenHeight = metrics.heightPixels
                    )

            // A visual match can point to a Compose wrapper whose ACTION_CLICK
            // returns true without activating the visible button. Once two
            // screenshots confirm a stable target, a gesture at its center is
            // deterministic for both textless and canvas-based controls.
                    if (matchResult.found) {
                        Log.d(TAG, "PATH2A_VISUAL_BOUNDS_CONFIRMED Score: ${matchResult.score}")
                    }

            // --- PATH 2B: Gesture Fallback ---
                    Log.d(TAG, "PATH2A_FAILED: ${matchResult.reason}. Falling back to PATH2B.")
            
            // Check device capabilities for gestures
                    if (!canDoGestures()) {
                        Log.d(TAG, "PATH2B_UNSUPPORTED_DEVICE")
                        return OrchestrationResult(DetectionPath.PATH2B_GESTURE, DetectionResult(true),
                            screenPoint = PointSnapshot(snap2.buttonBounds.centerX(), snap2.buttonBounds.centerY()),
                            canExecuteAction = false,
                            reason = "PATH2B_UNSUPPORTED_DEVICE")
                    }

                    return OrchestrationResult(
                        path = DetectionPath.PATH2B_GESTURE,
                        detection = DetectionResult(true),
                        screenPoint = PointSnapshot(snap2.buttonBounds.centerX(), snap2.buttonBounds.centerY()),
                        canExecuteAction = true
                    )
                } finally {
                    if (!screenshot2.isRecycled) screenshot2.recycle()
                }
            } finally {
                if (!screenshot1.isRecycled) screenshot1.recycle()
            }
        }

        return OrchestrationResult(DetectionPath.PATH1_NODE, DetectionResult(false))
    }

    private fun canDoGestures(): Boolean {
        return service.packageManager.hasSystemFeature("android.hardware.touchscreen") ||
               service.packageManager.hasSystemFeature("android.hardware.faketouch")
    }

    private fun findNodeBySnapshot(root: AccessibilityNodeInfo, text: String): AccessibilityNodeInfo? {
        val nodes = root.findAccessibilityNodeInfosByText(text)
        return nodes.firstOrNull()
    }

    private fun findNodeByResourceSuffix(node: AccessibilityNodeInfo, suffix: String): AccessibilityNodeInfo? {
        if (node.viewIdResourceName?.endsWith(suffix) == true) return node
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            findNodeByResourceSuffix(child, suffix)?.let { return it }
        }
        return null
    }

    private fun hasNetflixTvInterrupterStructure(root: AccessibilityNodeInfo): Boolean {
        val main = findNodeByResourceSuffix(root, "gibbonMain") ?: return false
        if (main.childCount < 2) return false
        val firstId = main.getChild(0)?.viewIdResourceName.orEmpty()
        val secondId = main.getChild(1)?.viewIdResourceName.orEmpty()
        return firstId.endsWith("playerContainer") && secondId.endsWith("gibbon")
    }

    fun close() {
        if (visualDetectorDelegate.isInitialized()) visualDetector.close()
    }

    data class OrchestrationResult(
        val path: DetectionPath,
        val detection: DetectionResult,
        val nodeToClick: AccessibilityNodeInfo? = null,
        val screenPoint: PointSnapshot? = null,
        val canExecuteAction: Boolean = true,
        val reason: String = ""
    )
}
