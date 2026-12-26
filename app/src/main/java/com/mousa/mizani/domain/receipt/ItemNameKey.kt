package com.mousa.mizani.domain.receipt

import java.util.Locale

/**
 * Decides when two typed item names are the same item: letter case, extra spaces and the
 * common Arabic spelling variants (hamza, taa marbuta, vowel marks) make no difference.
 */
object ItemNameKey {
    private val SPACES = Regex("""\s+""")
    private val MARKS = Regex("[\u064B-\u0652\u0640]")
    private val ALEF = Regex("[\u0622\u0623\u0625]")

    fun of(name: String): String = name.trim()
        .lowercase(Locale.ROOT)
        .replace(MARKS, "")
        .replace(ALEF, "\u0627")
        .replace('\u0629', '\u0647')
        .replace('\u0649', '\u064A')
        .replace(SPACES, " ")
}
