package com.mousa.mizani.presentation

import com.mousa.mizani.domain.repository.ItemPrice
import com.mousa.mizani.presentation.feature.receipt.ReceiptPricesUiState
import com.mousa.mizani.presentation.feature.receipt.ReceiptRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptPricesStateTest {

    private val chicken = ReceiptRow(id = 1, code = "0702", name = "Chicken", price = "2.490", isSelected = true)
    private val unnamed = ReceiptRow(id = 2, code = "0515", price = "0.790")

    @Test
    fun `only ticked items are saved, trimmed`() {
        val state = ReceiptPricesUiState(rows = listOf(chicken.copy(name = " Chicken "), unnamed.copy(name = "Cucumber")))

        assertEquals(listOf(ItemPrice("Chicken", 2.49)), state.pricesToSave())
        assertEquals(mapOf("0702" to "Chicken"), state.namesToRemember())
    }

    @Test
    fun `naming an item ticks it and clearing the name unticks it`() {
        val named = ReceiptPricesUiState(rows = listOf(unnamed)).withName(2, "Cucumber")
        assertTrue(named.rows.single().isSelected)

        assertFalse(named.withName(2, "").rows.single().isSelected)
    }

    @Test
    fun `renaming keeps an item the user unticked unticked`() {
        val state = ReceiptPricesUiState(rows = listOf(chicken.copy(isSelected = false))).withName(1, "Whole chicken")

        assertFalse(state.rows.single().isSelected)
    }

    @Test
    fun `saving needs a ticked item, and a name and price for each ticked one`() {
        assertFalse(ReceiptPricesUiState(rows = listOf(unnamed)).canSave)
        assertTrue(ReceiptPricesUiState(rows = listOf(chicken, unnamed)).canSave)
        assertFalse(ReceiptPricesUiState(rows = listOf(chicken, unnamed.copy(isSelected = true))).canSave)
        assertFalse(ReceiptPricesUiState(rows = listOf(chicken.copy(price = "0"))).canSave)
    }

    @Test
    fun `an item added by hand gets its own id`() {
        val state = ReceiptPricesUiState(rows = listOf(chicken, unnamed)).withNewRow()

        assertEquals(3, state.rows.map { it.id }.toSet().size)
    }

    @Test
    fun `suggests saved names that contain what was typed`() {
        val state = ReceiptPricesUiState(knownNames = listOf("Chicken", "Chickpeas", "Milk"))

        assertEquals(listOf("Chicken", "Chickpeas"), state.suggestionsFor("chick"))
        assertTrue(state.suggestionsFor("Chicken").isEmpty())
        assertTrue(state.suggestionsFor("").isEmpty())
    }
}
