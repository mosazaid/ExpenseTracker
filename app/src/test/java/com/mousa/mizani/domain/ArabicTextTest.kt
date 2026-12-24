package com.mousa.mizani.domain

import com.mousa.mizani.domain.receipt.ArabicText
import org.junit.Assert.assertEquals
import org.junit.Test

/** The Arabic model reads the picture left to right; the text has to be put back in reading order. */
class ArabicTextTest {

    private val letters = listOf("a", "b")

    /** One step's scores: blank, then each letter, then the space. */
    private fun step(best: Int, score: Float = 0.9f) = FloatArray(4) { if (it == best) score else 0f }

    @Test
    fun `letters read left to right are put in Arabic reading order`() {
        assertEquals("بطاطا حلوة", ArabicText.inReadingOrder("ةولح اطاطب"))
    }

    @Test
    fun `numbers and Latin words keep their own order`() {
        assertEquals("لبن 700 غم", ArabicText.inReadingOrder("مغ 700 نبل"))
        assertEquals("حليب 1.5 Pinar", ArabicText.inReadingOrder("Pinar 1.5 بيلح"))
    }

    @Test
    fun `text without Arabic is left as it is`() {
        assertEquals("Milk 2 L", ArabicText.inReadingOrder("Milk 2 L"))
    }

    @Test
    fun `repeated steps are one letter and a blank separates two`() {
        val steps = listOf(step(1), step(1), step(0), step(1), step(3), step(2))

        assertEquals("aa b", ArabicText.decode(steps, letters))
    }

    @Test
    fun `an unsure reading gives nothing`() {
        assertEquals("", ArabicText.decode(listOf(step(1, 0.3f), step(2, 0.4f)), letters))
        assertEquals("", ArabicText.decode(listOf(step(0)), letters))
    }
}
