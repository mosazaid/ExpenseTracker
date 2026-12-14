package com.mousa.mizani.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Keeps the English and Arabic string resources in step: the same keys, the same placeholders,
 * all six Arabic plural forms, and no bare `%` that would break `String.format`.
 */
class StringResourceParityTest {

    /** [formatted] is false for `formatted="false"` strings, which are never passed to format. */
    private data class Entry(val name: String, val texts: Map<String, String>, val formatted: Boolean = true)

    private val resDir: File = listOf(File("src/main/res"), File("app/src/main/res"))
        .firstOrNull { it.isDirectory }
        ?: error("res directory not found from ${File(".").absolutePath}")

    private fun load(folder: String): Map<String, Entry> {
        val files = File(resDir, folder)
            .listFiles { f -> f.name.startsWith("strings") && f.name.endsWith(".xml") }
            .orEmpty()
        val entries = mutableMapOf<String, Entry>()
        files.forEach { file ->
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val strings = doc.getElementsByTagName("string")
            for (i in 0 until strings.length) {
                val e = strings.item(i) as Element
                if (e.getAttribute("translatable") == "false") continue
                val name = e.getAttribute("name")
                val formatted = e.getAttribute("formatted") != "false"
                val previous = entries.put(name, Entry(name, mapOf("" to e.textContent), formatted))
                assertTrue("Duplicate key $name in $folder", previous == null)
            }
            val plurals = doc.getElementsByTagName("plurals")
            for (i in 0 until plurals.length) {
                val e = plurals.item(i) as Element
                val items = e.getElementsByTagName("item")
                val texts = (0 until items.length).associate {
                    val item = items.item(it) as Element
                    item.getAttribute("quantity") to item.textContent
                }
                val name = "plurals/" + e.getAttribute("name")
                val previous = entries.put(name, Entry(name, texts))
                assertTrue("Duplicate key $name in $folder", previous == null)
            }
        }
        return entries
    }

    private val english = load("values")
    private val arabic = load("values-ar")

    @Test
    fun `English and Arabic define the same keys`() {
        assertEquals("Keys missing in values-ar", emptySet<String>(), english.keys - arabic.keys)
        assertEquals("Keys missing in values", emptySet<String>(), arabic.keys - english.keys)
    }

    @Test
    fun `Arabic plurals define all six quantities`() {
        val required = setOf("zero", "one", "two", "few", "many", "other")
        val incomplete = arabic.values
            .filter { it.name.startsWith("plurals/") && it.texts.keys != required }
            .map { "${it.name} has ${it.texts.keys}" }

        assertEquals(emptyList<String>(), incomplete)
    }

    @Test
    fun `translations use the same placeholders as English`() {
        val mismatched = english.values.mapNotNull { en ->
            val ar = arabic[en.name] ?: return@mapNotNull null
            val enArgs = en.texts.values.flatMap(::placeholders).toSet()
            val arArgs = ar.texts.values.flatMap(::placeholders).toSet()
            // A plural form may leave out the count ("one item" / "بند واحد").
            val matches = enArgs == arArgs ||
                en.name.startsWith("plurals/") && (enArgs - COUNT) == (arArgs - COUNT)
            if (matches) null else "${en.name}: $enArgs vs $arArgs"
        }

        assertEquals(emptyList<String>(), mismatched)
    }

    @Test
    fun `formatted strings have no bare percent sign`() {
        // Only strings with arguments go through String.format; plain text may show "100%".
        val bad = (english.values + arabic.values).filter { it.formatted }.flatMap { entry ->
            entry.texts.values
                .filter { placeholders(it).isNotEmpty() && PLACEHOLDER.replace(it, "").contains('%') }
                .map { "${entry.name}: $it" }
        }

        assertEquals(emptyList<String>(), bad)
    }

    private fun placeholders(text: String): List<String> =
        PLACEHOLDER.findAll(text).map { it.value }.filter { it != "%%" }.toList()

    private companion object {
        // No space flag: "20% for" is prose, not a "% f" placeholder.
        val PLACEHOLDER = Regex("""%%|%(\d+\$)?[-#+0,(]*\d*(\.\d+)?[sdfxXc]""")
        val COUNT = setOf("%d", "%1\$d")
    }
}
