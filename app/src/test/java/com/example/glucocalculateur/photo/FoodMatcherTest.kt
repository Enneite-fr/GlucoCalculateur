package com.example.glucocalculateur.photo

import com.example.glucocalculateur.data.FoodEntity
import com.example.glucocalculateur.data.INITIAL_FOODS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rapprochements avec la liste d'aliments fournie dans l'application. */
class FoodMatcherTest {
    private fun matcher(vararg extra: FoodEntity) =
        FoodMatcher(INITIAL_FOODS + extra, { it.name }, { it.carbsPer100g })

    private fun match(name: String, state: FoodState?) = matcher().match(name, state)?.item?.name

    @Test
    fun findsCommonFoods() {
        assertEquals("Riz blanc, cuit, sans sel ajouté", match("Riz blanc", FoodState.COOKED))
        assertEquals("Haricot vert, cuit", match("Haricots verts", FoodState.COOKED))
        assertEquals("Carotte crue", match("Carottes râpées", FoodState.RAW))
        assertEquals("Pomme, chair sans peau, crue (aliment moyen)", match("Pomme", FoodState.RAW))
        assertEquals("Pomme de terre, rôtie/cuite au four", match("Pommes de terre", FoodState.COOKED))
        assertEquals("Salade verte, crue, sans assaisonnement", match("Salade verte", FoodState.RAW))
        assertEquals("Petits pois, cuits", match("Petits pois", FoodState.COOKED))
        assertTrue(match("Purée de pommes de terre", FoodState.COOKED)!!.startsWith("Purée de pomme de terre"))
        assertTrue(match("Baguette", FoodState.COOKED)!!.startsWith("Pain de tradition"))
        assertTrue(match("Pain", null)!!.startsWith("Pain de tradition"))
    }

    @Test
    fun neverConfusesCookedWithRawOrDry() {
        assertEquals("Lentille verte, bouillie/cuite à l'eau", match("Lentilles vertes", FoodState.COOKED))
        assertEquals("Lentille verte, sèche", match("Lentilles vertes", FoodState.DRY))
        // La liste ne contient que le haricot rouge sec.
        assertNull(match("Haricots rouges", FoodState.COOKED))
        assertNull(match("Haricots rouges", null))
    }

    @Test
    fun rejectsPartialMatches() {
        assertNull(match("Poulet au curry", FoodState.COOKED))
        assertNull(match("Riz cantonais", FoodState.COOKED))
        assertNull(match("Sauce tomate", FoodState.COOKED))
        assertNull(match("Pâtes blanches", FoodState.COOKED))
        assertNull(match("Frites", FoodState.COOKED))
        assertNull(match("Steak haché", FoodState.COOKED))
        assertNull(match("Chips", FoodState.RAW)?.takeUnless { it.startsWith("Chips") })
    }

    @Test
    fun flagsChoicesWithDifferentCarbs() {
        assertTrue(matcher().match("Riz", FoodState.COOKED)!!.ambiguous)
        assertFalse(matcher().match("Riz blanc", FoodState.COOKED)!!.ambiguous)
        assertFalse(matcher().match("Pain", null)!!.ambiguous)
    }

    @Test
    fun reusesFoodsCreatedFromEarlierPhotos() {
        val chicken = FoodEntity(id = 1, name = "Poulet rôti (estimé)", carbsPer100g = 0.0)
        assertEquals(chicken, matcher(chicken).match("Poulet rôti", FoodState.COOKED)?.item)
        val exact = FoodEntity(id = 2, name = "Riz cantonais", carbsPer100g = 25.0)
        assertEquals(exact, matcher(exact).match("riz cantonais", FoodState.COOKED)?.item)
    }
}
