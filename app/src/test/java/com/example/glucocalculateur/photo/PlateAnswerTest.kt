package com.example.glucocalculateur.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateAnswerTest {
    @Test
    fun promptIncludesOnlyAFilledDescription() {
        assertFalse(PlateAnswer.prompt(PlateKind.MEAL, "  ").contains("Description"))
        val hinted = PlateAnswer.prompt(PlateKind.MEAL, " riz complet, 150 g ")
        assertTrue(hinted.endsWith("## Description\nriz complet, 150 g"))
        val long = PlateAnswer.prompt(PlateKind.MEAL, "x".repeat(2_000)).substringAfterLast("\n")
        assertEquals(PlateAnswer.MAX_DESCRIPTION_LENGTH, long.length)
        assertTrue(PlateAnswer.prompt(PlateKind.RECIPE, "").contains("ingrédients de la recette"))
    }

    /** La lecture de la réponse dépend de ce format, quelle que soit la demande. */
    @Test
    fun everyPromptAsksForTheSameFormat() {
        PlateKind.entries.forEach { kind ->
            listOf("", "crêpes").forEach { description ->
                assertTrue(PlateAnswer.prompt(kind, description).contains("\nnom ; état ; poids ; glucides\n"))
            }
        }
    }

    @Test
    fun readsExpectedFormat() {
        assertEquals(
            listOf(
                RecognizedFood("Riz blanc", FoodState.COOKED, 150.0, 28.0),
                RecognizedFood("Tomate", FoodState.RAW, 80.0, 2.5)
            ),
            PlateAnswer.parse("riz blanc ; cuit ; 150 ; 28\ntomate ; cru ; 80 ; 2,5")
        )
    }

    @Test
    fun toleratesListsUnitsAndTables() {
        val foods = PlateAnswer.parse(
            """
            Voici les aliments :
            - **Haricot vert** ; cuite ; 120 g ; 4 g
            2. steak haché; cuit; environ 100 g; 0
            | brocoli | cuit | 60 | 2 |
            nom ; état ; poids ; glucides
            """.trimIndent()
        )
        assertEquals(listOf("Haricot vert", "Steak haché", "Brocoli"), foods.map { it.name })
        assertEquals(listOf(120.0, 100.0, 60.0), foods.map { it.weightGrams })
        assertEquals(listOf(4.0, 0.0, 2.0), foods.map { it.carbsPer100g })
    }

    @Test
    fun keepsFoodWithoutReadableValues() {
        assertEquals(
            listOf(RecognizedFood("Pain", FoodState.COOKED, null, null)),
            PlateAnswer.parse("pain ; cuit ; inconnu ; 250")
        )
        assertEquals(listOf(RecognizedFood("Pain", null, 50.0, 55.0)), PlateAnswer.parse("pain ; 50 ; 55"))
    }

    @Test
    fun noFood() {
        assertTrue(PlateAnswer.parse("AUCUN").isEmpty())
        assertTrue(PlateAnswer.parse("").isEmpty())
    }
}
