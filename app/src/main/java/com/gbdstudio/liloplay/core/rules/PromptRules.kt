package com.gbdstudio.liloplay.core.rules

object PromptRules {
    // Funciona em qualquer app/site, inclusive players baseados em JW Player/JW Stream.
    val ALLOWED_BUTTON_TEXTS = listOf(
        "continuar", "continuar assistindo", "retomar", "reproduzir", "assistir", "sim", "estou assistindo",
        "eu ainda estou assistindo",
        "continue", "continue watching", "keep watching", "resume", "play", "watch now", "yes", "i'm still watching"
    )

    val FORBIDDEN_WORDS = listOf(
        "sair", "voltar", "cancelar", "fechar", "encerrar", "parar",
        "exit", "cancel", "close", "stop", "sign out"
    )

    val FORBIDDEN_TEXTS = FORBIDDEN_WORDS

    val TRIGGER_PHRASES = listOf(
        "ainda esta assistindo", "voce ainda esta assistindo", "voce esta ai",
        "continuar assistindo", "deseja continuar assistindo", "quer continuar assistindo",
        "confirme que esta assistindo", "reproducao pausada", "video pausado",
        "are you still watching", "are you still there", "still there", "still watching",
        "continue watching", "keep watching", "want to continue watching",
        "do you want to continue", "playback paused", "video paused",
        "confirm you are still watching"
    )

    val TRIGGER_TEXTS = TRIGGER_PHRASES

    val SKIP_INTRO_BUTTON_TEXTS = listOf(
        "pular abertura", "pular introducao", "pular intro", "skip intro", "skip opening"
    )
    val SKIP_RECAP_BUTTON_TEXTS = listOf(
        "pular recapitulacao", "pular resumo", "skip recap"
    )
    val NEXT_EPISODE_BUTTON_TEXTS = listOf(
        "proximo episodio", "reproduzir proximo", "assistir proximo", "next episode", "play next"
    )

    const val MIN_SCORE_THRESHOLD = 50
    const val SCORE_EXACT_BUTTON = 100
    const val SCORE_CONTAINS_BUTTON = 50
    const val SCORE_CLICKABLE = 20
    const val SCORE_CLASS_IS_BUTTON = 10
    const val SCORE_HAS_ID = 5
}
