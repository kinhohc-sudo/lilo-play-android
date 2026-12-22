package com.gbdstudio.liloplay.core.rules

import com.gbdstudio.liloplay.core.model.DetectionResult
import com.gbdstudio.liloplay.core.model.UiNodeSnapshot
import com.gbdstudio.liloplay.core.text.TextNormalizer
import java.util.ArrayDeque

class ContinueWatchingRuleEngine {
    companion object {
        private const val MAX_TREE_NODES = 500
    }

    fun analyze(root: UiNodeSnapshot, minScore: Int = PromptRules.MIN_SCORE_THRESHOLD): DetectionResult {
        val nodes = collectNodes(root) ?: return DetectionResult(
            isMatch = false,
            reason = "Árvore de acessibilidade excedeu o limite de segurança"
        )

        var foundTrigger: String? = null
        for (node in nodes) {
            val text = TextNormalizer.normalize(node.text)
            val description = TextNormalizer.normalize(node.contentDescription)
            val trigger = PromptRules.TRIGGER_PHRASES.firstOrNull { phrase ->
                val normalizedPhrase = TextNormalizer.normalize(phrase)
                text.contains(normalizedPhrase) || description.contains(normalizedPhrase)
            }
            if (trigger != null) {
                foundTrigger = trigger
                break
            }
        }

        if (foundTrigger == null) {
            return DetectionResult(isMatch = false, reason = "Nenhum gatilho conhecido encontrado")
        }

        val candidates = nodes.mapNotNull { node ->
            val score = calculateScore(node)
            if (score > 0 && score >= minScore) node to score else null
        }.sortedByDescending { it.second }

        if (candidates.isEmpty()) {
            return DetectionResult(
                isMatch = false,
                triggerPhrase = foundTrigger,
                reason = "Gatilho encontrado, mas nenhum botão permitido atingiu a pontuação mínima"
            )
        }

        val bestScore = candidates.first().second
        val bestCandidates = candidates.filter { it.second == bestScore }
        if (bestCandidates.size != 1) {
            return DetectionResult(
                isMatch = false,
                triggerPhrase = foundTrigger,
                reason = "Ambiguidade: mais de um botão recebeu a mesma pontuação"
            )
        }

        return DetectionResult(
            isMatch = true,
            score = bestScore,
            candidate = bestCandidates.first().first,
            triggerPhrase = foundTrigger,
            reason = "Aviso de continuidade validado"
        )
    }

    private fun collectNodes(root: UiNodeSnapshot): List<UiNodeSnapshot>? {
        val result = ArrayList<UiNodeSnapshot>()
        val pending = ArrayDeque<UiNodeSnapshot>()
        pending.addLast(root)

        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            result.add(node)
            if (result.size > MAX_TREE_NODES) return null
            node.children.forEach { child -> pending.addLast(child) }
        }
        return result
    }

    private fun calculateScore(node: UiNodeSnapshot): Int {
        val text = TextNormalizer.normalize(node.text)
        val description = TextNormalizer.normalize(node.contentDescription)

        if (PromptRules.FORBIDDEN_WORDS.any { word ->
                val normalizedWord = TextNormalizer.normalize(word)
                text.contains(normalizedWord) || description.contains(normalizedWord)
            }) {
            return -1
        }

        val exact = PromptRules.ALLOWED_BUTTON_TEXTS.any { allowed ->
            val normalizedAllowed = TextNormalizer.normalize(allowed)
            text == normalizedAllowed || description == normalizedAllowed
        }

        var score = when {
            exact -> PromptRules.SCORE_EXACT_BUTTON
            PromptRules.ALLOWED_BUTTON_TEXTS.any { allowed ->
                val normalizedAllowed = TextNormalizer.normalize(allowed)
                text.contains(normalizedAllowed) || description.contains(normalizedAllowed)
            } -> PromptRules.SCORE_CONTAINS_BUTTON
            else -> 0
        }

        if (score == 0) return 0
        if (node.isClickable) score += PromptRules.SCORE_CLICKABLE
        if (node.className?.lowercase()?.contains("button") == true) {
            score += PromptRules.SCORE_CLASS_IS_BUTTON
        }
        if (!node.resourceName.isNullOrEmpty()) score += PromptRules.SCORE_HAS_ID
        return score
    }
}
