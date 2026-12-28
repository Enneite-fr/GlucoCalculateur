package com.example.glucocalculateur.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.glucocalculateur.ui.AppLanguage
import com.example.glucocalculateur.ui.theme.GlucoCalculateurTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LanguagePickerTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val chosen = mutableListOf<AppLanguage>()

    @Before
    fun showPicker() {
        rule.setContent {
            GlucoCalculateurTheme(darkTheme = false) {
                LanguagePicker(selected = AppLanguage.FRENCH_FR, onSelect = { chosen += it })
            }
        }
    }

    /** Fermée, la liste ne montre que la langue actuelle ; ouverte, elle propose les autres. */
    @Test
    fun choosesAnotherLanguage() {
        rule.onNodeWithText(AppLanguage.ENGLISH_GB.nativeName!!).assertDoesNotExist()

        rule.onNodeWithText(AppLanguage.FRENCH_FR.nativeName!!).performClick()
        rule.onNodeWithText(AppLanguage.ENGLISH_GB.nativeName!!).performClick()

        assertEquals(listOf(AppLanguage.ENGLISH_GB), chosen)
        rule.onNodeWithText(AppLanguage.ENGLISH_GB.nativeName!!).assertDoesNotExist()
    }

    /** Reprendre la langue actuelle ne doit pas recréer l'écran. */
    @Test
    fun currentLanguageIsMarkedAndDoesNothing() {
        rule.onNodeWithText(AppLanguage.FRENCH_FR.nativeName!!).performClick()

        rule.onNode(hasText(AppLanguage.FRENCH_FR.nativeName!!) and hasAnyAncestor(isPopup()))
            .assertIsSelected()
            .performClick()

        assertEquals(emptyList<AppLanguage>(), chosen)
    }
}
