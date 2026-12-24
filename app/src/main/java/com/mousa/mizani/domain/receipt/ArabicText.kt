package com.mousa.mizani.domain.receipt

/** Turns the Arabic model's scores into text (ADR-011). */
object ArabicText {
    private const val BLANK = 0
    private const val MIN_CONFIDENCE = 0.6
    private val ARABIC_LETTER = Regex("[\u0620-\u064A\u066E-\u06D3]")

    /** Digits and Latin letters, with the marks between them, read left to right even inside Arabic. */
    private val LEFT_TO_RIGHT = Regex("[0-9A-Za-z\u0660-\u0669]+(?:[.,/x*-][0-9A-Za-z\u0660-\u0669]+)*")

    /**
     * Each step scores a blank, then every one of [letters], then a space. A letter counts once
     * until another step wins. Empty when the reading is too unsure to be worth correcting.
     */
    fun decode(steps: List<FloatArray>, letters: List<String>): String {
        val best = steps.map { scores -> scores.indices.maxBy { scores[it] } }
        val kept = best.indices.filter { best[it] != BLANK && (it == 0 || best[it] != best[it - 1]) }
        if (kept.isEmpty() || kept.map { steps[it][best[it]] }.average() < MIN_CONFIDENCE) return ""
        return inReadingOrder(kept.joinToString("") { letters.getOrElse(best[it] - 1) { " " } })
    }

    fun inReadingOrder(picture: String): String {
        val text = picture.trim()
        if (!ARABIC_LETTER.containsMatchIn(text)) return text
        return text.reversed().replace(LEFT_TO_RIGHT) { it.value.reversed() }
    }
}
