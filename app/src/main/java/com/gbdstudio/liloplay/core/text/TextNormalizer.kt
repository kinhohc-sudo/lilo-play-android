package com.gbdstudio.liloplay.core.text

import java.text.Normalizer
import java.util.Locale

object TextNormalizer {
    private val REGEX_UNACCENTED = "\\p{InCombiningDiacriticalMarks}+".toRegex()

    fun normalize(text: String?): String {
        if (text == null) return ""
        
        var normalized = text.lowercase(Locale.ROOT)
        normalized = Normalizer.normalize(normalized, Normalizer.Form.NFD)
        normalized = REGEX_UNACCENTED.replace(normalized, "")
        normalized = normalized.replace(Regex("[^a-z0-9\\s]"), " ")
        normalized = normalized.replace(Regex("\\s+"), " ").trim()
        
        return normalized
    }
}
