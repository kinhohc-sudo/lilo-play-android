package com.gbdstudio.liloplay.accessibility.visual

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.gbdstudio.liloplay.core.text.TextNormalizer
import kotlin.math.abs

class VisualNodeMatcher {
    fun findNodeAtBounds(
        root: AccessibilityNodeInfo?,
        targetBounds: RectSnapshot,
        targetText: String,
        screenWidth: Int,
        screenHeight: Int
    ): VisualNodeMatchResult {
        if (root == null) return VisualNodeMatchResult(false, reason = "Root node is null")
        if (targetBounds.width() <= 0 || targetBounds.height() <= 0) {
            return VisualNodeMatchResult(false, reason = "Target bounds are empty")
        }

        val candidates = mutableListOf<NodeCandidate>()
        val androidTargetBounds = Rect(
            targetBounds.left,
            targetBounds.top,
            targetBounds.right,
            targetBounds.bottom
        )
        collectCandidates(root, androidTargetBounds, targetText, candidates, 0)

        if (candidates.isEmpty()) {
            return VisualNodeMatchResult(false, reason = "No candidates found in area")
        }

        val sorted = candidates.sortedByDescending { it.score }
        val best = sorted.first()

        if (sorted.size > 1) {
            val secondBest = sorted[1]
            if (best.score - secondBest.score < 0.1f) {
                return VisualNodeMatchResult(
                    found = false,
                    ambiguous = true,
                    reason = "Ambiguous candidates with similar scores"
                )
            }
        }

        var finalNode = best.node
        if (!finalNode.isClickable) {
            finalNode = findClickableAncestor(finalNode, androidTargetBounds)
                ?: return VisualNodeMatchResult(
                    found = false,
                    reason = "Best candidate and its ancestors are not clickable"
                )
        }

        return VisualNodeMatchResult(
            found = true,
            node = finalNode,
            matchedBounds = best.bounds.toSnapshot(),
            score = best.score,
            reason = "Best match found"
        )
    }

    private fun collectCandidates(
        node: AccessibilityNodeInfo,
        targetBounds: Rect,
        targetText: String,
        candidates: MutableList<NodeCandidate>,
        nodeCount: Int
    ): Int {
        if (nodeCount >= 500) return nodeCount
        var currentCount = nodeCount + 1

        val nodeBounds = Rect()
        node.getBoundsInScreen(nodeBounds)
        if (Rect.intersects(nodeBounds, targetBounds)) {
            val score = calculateScore(node, nodeBounds, targetBounds, targetText)
            if (score > 0.3f) {
                candidates.add(NodeCandidate(node, Rect(nodeBounds), score))
            }
        }

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            currentCount = collectCandidates(child, targetBounds, targetText, candidates, currentCount)
            if (currentCount >= 500) break
        }
        return currentCount
    }

    private fun calculateScore(
        node: AccessibilityNodeInfo,
        nodeBounds: Rect,
        targetBounds: Rect,
        targetText: String
    ): Float {
        var score = 0f
        val intersection = Rect()
        if (intersection.setIntersect(nodeBounds, targetBounds)) {
            val intersectionArea = (intersection.width() * intersection.height()).toFloat()
            val targetArea = (targetBounds.width() * targetBounds.height()).toFloat()
            val nodeArea = (nodeBounds.width() * nodeBounds.height()).toFloat()
            if (targetArea <= 0f) return 0f

            score += (intersectionArea / targetArea) * 0.5f
            if (nodeArea > targetArea * 2f) score -= 0.2f
        }

        val distance = kotlin.math.hypot(
            (targetBounds.centerX() - nodeBounds.centerX()).toDouble(),
            (targetBounds.centerY() - nodeBounds.centerY()).toDouble()
        ).toFloat()
        val maxDimension = maxOf(targetBounds.width(), targetBounds.height()).toFloat()
        if (maxDimension > 0f && distance < maxDimension) {
            score += (1f - distance / maxDimension) * 0.2f
        }

        val normalizedTarget = TextNormalizer.normalize(targetText)
        val normalizedText = TextNormalizer.normalize(node.text?.toString())
        val normalizedDescription = TextNormalizer.normalize(node.contentDescription?.toString())
        if (normalizedTarget.isNotBlank() &&
            (normalizedTarget in normalizedText || normalizedTarget in normalizedDescription)) {
            score += 0.3f
        }

        if (node.isClickable) score += 0.1f
        if (node.isEnabled) score += 0.05f
        if (node.isVisibleToUser) score += 0.05f
        return score.coerceIn(0f, 1f)
    }

    private fun findClickableAncestor(
        node: AccessibilityNodeInfo,
        targetBounds: Rect
    ): AccessibilityNodeInfo? {
        var current = node.parent
        var depth = 0
        while (current != null && depth < 5) {
            val bounds = Rect()
            current.getBoundsInScreen(bounds)
            if (!Rect.intersects(bounds, targetBounds)) break
            if (current.isClickable && current.isEnabled) return current
            current = current.parent
            depth++
        }
        return null
    }

    private data class NodeCandidate(
        val node: AccessibilityNodeInfo,
        val bounds: Rect,
        val score: Float
    )
}
