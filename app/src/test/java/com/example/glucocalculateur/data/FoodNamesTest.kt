package com.example.glucocalculateur.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FoodNamesTest {
    @Test
    fun cleanRemovesBomAndExtraSpaces() {
        assertEquals("Pâte brisée", FoodNames.clean("\uFEFF  Pâte   brisée "))
    }

    @Test
    fun keyIgnoresCaseIncludingAccentedLetters() {
        assertEquals(FoodNames.key("ÉPINARD cru"), FoodNames.key(" épinard  Cru"))
    }

    @Test
    fun firstAvailableKeepsFreeName() {
        assertEquals("Crêpes – variante", FoodNames.firstAvailable("Crêpes – variante", listOf("Crêpes")))
    }

    @Test
    fun firstAvailableNumbersTakenNamesIgnoringCase() {
        val taken = listOf("CRÊPES – variante", "Crêpes –  Variante 2")
        assertEquals("Crêpes – variante 3", FoodNames.firstAvailable("Crêpes – variante", taken))
    }
}
