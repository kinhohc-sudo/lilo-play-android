package com.gbdstudio.liloplay.core.model

data class DetectionResult(
    val isMatch: Boolean,
    val score: Int = 0,
    val candidate: UiNodeSnapshot? = null,
    val triggerPhrase: String? = null,
    val reason: String? = null
)
