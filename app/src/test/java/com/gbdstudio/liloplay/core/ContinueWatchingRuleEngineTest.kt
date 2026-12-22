package com.gbdstudio.liloplay.core

import com.gbdstudio.liloplay.core.model.UiNodeSnapshot
import com.gbdstudio.liloplay.core.rules.ContinueWatchingRuleEngine
import com.gbdstudio.liloplay.core.text.TextNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContinueWatchingRuleEngineTest {
    private val engine = ContinueWatchingRuleEngine()

    private fun node(
        text: String? = null,
        clickable: Boolean = false,
        className: String? = null,
        resourceName: String? = null,
        children: List<UiNodeSnapshot> = emptyList()
    ) = UiNodeSnapshot(
        text = text,
        className = className,
        isClickable = clickable,
        resourceName = resourceName,
        children = children
    )

    @Test
    fun recognizesKnownPromptAndUniqueContinueButton() {
        val tree = node(children = listOf(
            node(text = "Você ainda está assistindo?"),
            node(
                text = "Continuar",
                clickable = true,
                className = "android.widget.Button",
                resourceName = "continue_button"
            )
        ))

        val result = engine.analyze(tree)

        assertTrue(result.isMatch)
        assertEquals("Continuar", result.candidate?.text)
    }

    @Test
    fun rejectsAmbiguousEqualScoreButtons() {
        val tree = node(children = listOf(
            node(text = "Continue watching"),
            node(text = "Continue", clickable = true, className = "Button", resourceName = "continue_a"),
            node(text = "Continue", clickable = true, className = "Button", resourceName = "continue_b")
        ))

        assertFalse(engine.analyze(tree).isMatch)
    }

    @Test
    fun doesNotSelectForbiddenButton() {
        val tree = node(children = listOf(
            node(text = "Are you still watching?"),
            node(text = "Cancel", clickable = true, className = "Button", resourceName = "cancel"),
            node(text = "Continue", clickable = true, className = "Button", resourceName = "continue")
        ))

        val result = engine.analyze(tree)

        assertTrue(result.isMatch)
        assertEquals("Continue", result.candidate?.text)
    }

    @Test
    fun oversizedTreeFailsClosed() {
        val manyNodes = (1..501).map { node(text = "Decorative element " + it) }
        val result = engine.analyze(node(children = manyNodes))
        assertFalse(result.isMatch)
        assertTrue(result.reason.orEmpty().contains("limite"))
    }

    @Test
    fun normalizerRemovesAccentsAndPunctuation() {
        assertEquals("voce ainda esta assistindo", TextNormalizer.normalize("VOCÊ ainda está assistindo?"))
    }
}
