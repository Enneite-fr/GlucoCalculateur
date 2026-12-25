package com.example.glucocalculateur.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.glucocalculateur.R
import com.example.glucocalculateur.data.FoodEntity
import com.example.glucocalculateur.data.MealItemDraft
import com.example.glucocalculateur.photo.AiProvider
import com.example.glucocalculateur.photo.ConnectedAi
import com.example.glucocalculateur.photo.PlateAnalyzer
import com.example.glucocalculateur.photo.PlateAnswer
import com.example.glucocalculateur.photo.PlateItem
import com.example.glucocalculateur.photo.PlateKind
import com.example.glucocalculateur.photo.PlateSource
import com.example.glucocalculateur.photo.setup.SetupGoal
import com.example.glucocalculateur.ui.theme.GlucoCalculateurTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Parcours complet avec une IA simulée : photo, correction, puis ajout au repas. */
@RunWith(AndroidJUnit4::class)
class PhotoMealScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val rice = FoodEntity(id = 1, name = "Riz blanc, cuit, sans sel ajouté", carbsPer100g = 33.2)

    private val analyzer = object : PlateAnalyzer {
        override val connectedTo = MutableStateFlow(ConnectedAi(AiProvider.MISTRAL, "IA simulée", hasConsent = false))
        val prompts = mutableListOf<String>()

        @Composable
        override fun ConnectionScreen(goal: SetupGoal, onDone: (connected: Boolean) -> Unit) = Unit
        override fun giveConsent() {
            connectedTo.value = connectedTo.value.copy(hasConsent = true)
        }
        override suspend fun analyze(photo: Bitmap, prompt: String): String {
            prompts += prompt
            return "riz blanc ; cuit ; 150 ; 28\nsteak haché ; cuit ; 100 ; 1"
        }
    }

    private fun string(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun scrollTo(text: String) {
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    /** Affiche l'écran, choisit une photo, la décrit et attend le résultat de l'analyse. */
    private fun analyzePhoto(
        kind: PlateKind,
        description: String,
        preparePlate: suspend (List<PlateItem>, String?) -> List<MealItemDraft> = { _, _ -> emptyList() },
        onAdd: (List<MealItemDraft>) -> Unit = {}
    ) {
        val photo = File(rule.activity.cacheDir, "test.jpg")
        photo.outputStream().use {
            Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, 80, it)
        }
        // La galerie renvoie aussitôt la photo de test.
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?
                ) {
                    dispatchResult(requestCode, Uri.fromFile(photo))
                }
            }
        }
        rule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                GlucoCalculateurTheme(darkTheme = false) {
                    PhotoMealScreen(
                        analyzer = analyzer,
                        kind = kind,
                        foods = listOf(rice),
                        recipes = emptyList(),
                        foodMap = mapOf(rice.id to rice),
                        recipeMap = emptyMap(),
                        preparePlate = preparePlate,
                        saveFood = { _, _, _ -> error("inattendu") },
                        onAdd = onAdd,
                        onClose = {}
                    )
                }
            }
        }

        rule.onNodeWithText(string(R.string.photo_choose)).performClick()
        rule.waitUntil(10_000) { rule.onAllNodes(hasScrollToNodeAction() and hasAnyDescendant(hasSetTextAction())).fetchSemanticsNodes().isNotEmpty() }
        // Rien ne part avant la demande explicite.
        assertEquals(emptyList<String>(), analyzer.prompts)
        rule.onNode(hasSetTextAction()).performTextInput(description)
        scrollTo(string(R.string.photo_start))
        rule.onNodeWithText(string(R.string.photo_start)).performClick()
        // Sans accord, rien n'est envoyé ; la demande revient au prochain essai.
        rule.onNodeWithText(string(R.string.cancel)).performClick()
        rule.waitForIdle()
        assertEquals(emptyList<String>(), analyzer.prompts)
        rule.onNodeWithText(string(R.string.photo_start)).performClick()
        rule.onNodeWithText(string(R.string.ai_consent_accept)).performClick()
        // Le total, toujours visible, apparaît avec le résultat de l'analyse.
        rule.waitUntil(10_000) { rule.onAllNodesWithText(string(R.string.total_carbs_label)).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(listOf(PlateAnswer.prompt(kind, description)), analyzer.prompts)
    }

    @Test
    fun recipeModeOffersNoNestedRecipe() {
        analyzePhoto(PlateKind.RECIPE, "250 g de farine")
        scrollTo(string(R.string.photo_add_to_recipe))
        rule.onNodeWithText(string(R.string.photo_save_recipe)).assertDoesNotExist()
        rule.onNodeWithText(string(R.string.photo_add_to_meal)).assertDoesNotExist()
    }

    @Test
    fun checkedPlateIsAddedToMeal() {
        var prepared = emptyList<PlateItem>()
        var added = emptyList<MealItemDraft>()
        analyzePhoto(
            PlateKind.MEAL,
            "riz et steak",
            preparePlate = { items, _ ->
                prepared = items
                listOf(MealItemDraft.Food(rice.id, 1.0))
            },
            onAdd = { added = it }
        )

        // Le steak est absent des aliments : l'ajout reste bloqué tant qu'il n'est pas traité.
        scrollTo(string(R.string.photo_add_to_meal))
        rule.onNodeWithText(string(R.string.photo_add_to_meal)).assertIsNotEnabled()

        scrollTo(string(R.string.photo_create))
        rule.onNodeWithText(string(R.string.photo_create)).performClick()
        rule.onNode(hasText(string(R.string.carbs_label)) and hasSetTextAction()).performTextReplacement("0")
        // Le bouton du dialogue s'ajoute à celui de la ligne.
        rule.onAllNodesWithText(string(R.string.photo_create))[1].performClick()

        scrollTo(rice.name)
        rule.onNodeWithText("150", substring = true).performClick()
        rule.onNode(hasText(string(R.string.weight_label)) and hasSetTextAction()).performTextReplacement("180")
        rule.onNode(hasText(string(R.string.validate_btn)) and hasClickAction()).performClick()

        scrollTo(string(R.string.photo_add_to_meal))
        rule.onNodeWithText(string(R.string.photo_add_to_meal)).assertIsEnabled().performClick()
        rule.waitUntil(5_000) { added.isNotEmpty() }

        assertEquals(
            listOf(
                PlateItem(PlateSource.Food(rice.id), 180.0),
                PlateItem(PlateSource.New(string(R.string.photo_estimated_name, "Steak haché"), 0.0), 100.0)
            ),
            prepared
        )
    }
}
