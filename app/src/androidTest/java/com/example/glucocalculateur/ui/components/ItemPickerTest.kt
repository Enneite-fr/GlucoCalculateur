package com.example.glucocalculateur.ui.components

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.glucocalculateur.R
import com.example.glucocalculateur.data.FoodEntity
import com.example.glucocalculateur.data.MealItemDraft
import com.example.glucocalculateur.ui.theme.GlucoCalculateurTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ItemPickerTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    /** Le message « … ajouté » doit rester entier, au-dessus de la barre de navigation du téléphone. */
    @Test
    fun addedMessageStaysAboveNavigationBar() {
        val food = FoodEntity(id = 1, name = "Riz", carbsPer100g = 28.0)
        rule.activityRule.scenario.onActivity { it.enableEdgeToEdge() }
        rule.setContent {
            GlucoCalculateurTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize()) {
                    ItemPicker(
                        title = "Ajouter",
                        foods = listOf(food),
                        recipes = null,
                        foodMap = mapOf(food.id to food),
                        saveFood = { _, _, _ -> error("inattendu") },
                        onAdd = {},
                        onDone = {}
                    )
                }
            }
        }

        rule.onNodeWithText(food.name).performClick()
        rule.onNode(hasText(string(R.string.weight_label)) and hasSetTextAction()).performTextInput("100")
        rule.onNode(hasText(string(R.string.validate_btn)) and hasClickAction()).performClick()

        val message = rule.onNodeWithText(rule.activity.getString(R.string.item_added, food.name)).fetchSemanticsNode()
        val bottom = bottomOnScreen(message)
        val limit = rule.runOnUiThread {
            val decor = rule.activity.window.decorView
            val bars = ViewCompat.getRootWindowInsets(decor)!!.getInsets(WindowInsetsCompat.Type.navigationBars())
            decor.height - bars.bottom
        }
        assertTrue("Bas du message : $bottom px, limite visible : $limit px", bottom <= limit)
    }

    /** Recherche sans résultat : l'aliment se crée puis se pèse sans quitter le sélecteur. */
    @Test
    fun missingFoodIsCreatedThenWeighed() {
        val foods = mutableStateListOf(FoodEntity(id = 1, name = "Riz", carbsPer100g = 28.0))
        val added = mutableListOf<MealItemDraft>()
        rule.setContent {
            GlucoCalculateurTheme(darkTheme = false) {
                ItemPicker(
                    title = "Ajouter",
                    foods = foods,
                    recipes = null,
                    foodMap = foods.associateBy { it.id },
                    saveFood = { _, name, carbs -> FoodEntity(2, name, carbs).also(foods::add) },
                    onAdd = { added += it },
                    onDone = {}
                )
            }
        }

        rule.onNode(hasSetTextAction()).performTextInput("Quinoa")
        rule.onNodeWithText(string(R.string.create_food)).performClick()
        rule.onNode(hasText(string(R.string.carbs_label)) and hasSetTextAction()).performTextInput("21")
        rule.onNode(hasText(string(R.string.add)) and hasClickAction()).performClick()
        rule.onNode(hasText(string(R.string.weight_label)) and hasSetTextAction()).performTextInput("100")
        rule.onNode(hasText(string(R.string.validate_btn)) and hasClickAction()).performClick()

        rule.runOnIdle {
            assertEquals(FoodEntity(2, "Quinoa", 21.0), foods.last())
            assertEquals(listOf<MealItemDraft>(MealItemDraft.Food(2, 100.0)), added)
        }
    }

    private fun string(id: Int) = rule.activity.getString(id)

    private fun bottomOnScreen(node: SemanticsNode): Float {
        val root: RootForTest = node.root!!
        val location = IntArray(2)
        rule.runOnUiThread { (root as ViewRootForTest).view.getLocationOnScreen(location) }
        return location[1] + node.boundsInRoot.bottom
    }
}
