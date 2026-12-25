package com.example.glucocalculateur.photo

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.glucocalculateur.R
import com.example.glucocalculateur.photo.setup.AiSetup
import com.example.glucocalculateur.photo.setup.SetupGoal
import com.example.glucocalculateur.photo.setup.WelcomeScreen
import com.example.glucocalculateur.ui.theme.GlucoCalculateurTheme
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AiSetupTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var store: AiConnectionStore

    @Before
    fun setUp() {
        store = AiConnectionStore(rule.activity, "connexion_ia_test")
        store.clear()
    }

    @After
    fun tearDown() = store.clear()

    private fun string(id: Int, vararg args: Any) = rule.activity.getString(id, *args)
    private fun tap(id: Int) = rule.onNodeWithText(string(id)).performScrollTo().performClick()

    /** L'IA du téléphone est proposée dès l'accueil, mais seulement si le téléphone en a une. */
    @Test
    fun phoneAiIsOfferedOnWelcomeScreenWhenAvailable() {
        var available by mutableStateOf(false)
        var opened = false
        rule.setContent {
            GlucoCalculateurTheme(darkTheme = false) {
                WelcomeScreen(
                    onTry = null, onConnect = {}, onDevice = { opened = true }.takeIf { available },
                    onAdvanced = {}, onSkip = {}, onBack = {}
                )
            }
        }
        rule.onNodeWithText(string(R.string.ai_welcome_device)).assertDoesNotExist()
        rule.runOnIdle { available = true }
        tap(R.string.ai_welcome_device)
        rule.runOnIdle { assertTrue(opened) }
    }

    /** Le passage par le navigateur peut fermer l'application : l'assistant reprend à la même étape. */
    @Test
    fun assistantResumesAtTheSameStep() {
        var visit by mutableIntStateOf(0)
        rule.setContent {
            GlucoCalculateurTheme(darkTheme = false) {
                key(visit) { AiSetup(store, SetupGoal.CONNECT, onDone = {}) }
            }
        }
        tap(R.string.ai_welcome_connect)
        rule.onNodeWithContentDescription("${string(R.string.ai_choose)}, Infomaniak").performScrollTo().performClick()
        tap(R.string.ai_continue)
        tap(R.string.ai_step_done)
        rule.onNode(hasSetTextAction()).performScrollTo().performTextInput("12345")
        tap(R.string.ai_continue)
        rule.onNodeWithText(string(R.string.ai_step_infomaniak_key)).assertIsDisplayed()

        rule.runOnIdle { visit++ }
        rule.onNodeWithText(string(R.string.ai_step_infomaniak_key)).assertIsDisplayed()
        rule.onNodeWithText(string(R.string.ai_step_count, 4, 5)).assertIsDisplayed()
    }
}
