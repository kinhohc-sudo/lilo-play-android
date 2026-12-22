package com.gbdstudio.liloplay.accessibility

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.gbdstudio.liloplay.core.model.RectSnapshot
import com.gbdstudio.liloplay.core.model.UiNodeSnapshot

object AccessibilityTreeReader {
    private const val MAX_NODES = 500
    private const val MAX_DEPTH = 40

    fun readTree(root: AccessibilityNodeInfo?): UiNodeSnapshot? {
        if (root == null) return null
        val budget = intArrayOf(0)
        return readNode(root, 0, budget)
    }

    private fun readNode(
        node: AccessibilityNodeInfo,
        depth: Int,
        budget: IntArray
    ): UiNodeSnapshot? {
        if (depth > MAX_DEPTH || budget[0] >= MAX_NODES) return null
        budget[0]++

        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        val children = ArrayList<UiNodeSnapshot>(node.childCount.coerceAtMost(32))

        for (index in 0 until node.childCount) {
            if (budget[0] >= MAX_NODES) break
            val child = node.getChild(index) ?: continue
            readNode(child, depth + 1, budget)?.let(children::add)
        }

        return UiNodeSnapshot(
            text = node.text?.toString(),
            contentDescription = node.contentDescription?.toString(),
            resourceName = node.viewIdResourceName,
            className = node.className?.toString(),
            isClickable = node.isClickable,
            packageName = node.packageName?.toString(),
            boundsInScreen = RectSnapshot(bounds.left, bounds.top, bounds.right, bounds.bottom),
            children = children
        )
    }
}
