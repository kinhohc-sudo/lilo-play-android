package com.gbdstudio.liloplay.accessibility.visual

import android.graphics.Bitmap
import android.graphics.Rect
import com.gbdstudio.liloplay.core.rules.PromptRules
import com.gbdstudio.liloplay.core.text.TextNormalizer
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

class VisualPromptDetector {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    fun close() {
        recognizer.close()
    }

    suspend fun detectTriggerAndButton(bitmap: Bitmap): VisualDetectionSnapshot? {
        val image = InputImage.fromBitmap(bitmap, 0)
        return try {
            val result = recognizer.process(image).await()
            var foundTrigger: String? = null
            var foundButton: String? = null
            var buttonBounds: Rect? = null

            for (block in result.textBlocks) {
                val blockText = TextNormalizer.normalize(block.text)

                if (PromptRules.FORBIDDEN_TEXTS.any { forbidden ->
                        blockText.contains(TextNormalizer.normalize(forbidden))
                    }) {
                    continue
                }

                if (foundTrigger == null) {
                    foundTrigger = PromptRules.TRIGGER_TEXTS.firstOrNull { phrase ->
                        blockText.contains(TextNormalizer.normalize(phrase))
                    }
                }

                if (foundButton == null) {
                    for (line in block.lines) {
                        val lineText = TextNormalizer.normalize(line.text)
                        val button = PromptRules.ALLOWED_BUTTON_TEXTS.firstOrNull { allowed ->
                            lineText == TextNormalizer.normalize(allowed)
                        }
                        if (button != null) {
                            foundButton = button
                            buttonBounds = line.boundingBox
                            break
                        }
                    }
                }
                if (foundTrigger != null && foundButton != null) break
            }

            if (foundTrigger != null && foundButton != null && buttonBounds != null) {
                VisualDetectionSnapshot(
                    packageName = "",
                    windowId = null,
                    triggerText = foundTrigger,
                    buttonText = foundButton,
                    buttonBounds = buttonBounds.toSnapshot(),
                    timestamp = System.currentTimeMillis(),
                    confidence = 1.0f
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
