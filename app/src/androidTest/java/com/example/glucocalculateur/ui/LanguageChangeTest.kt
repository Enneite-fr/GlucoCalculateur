package com.example.glucocalculateur.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.os.LocaleListCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.glucocalculateur.MainActivity
import com.example.glucocalculateur.R
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Changer de langue depuis les paramètres recrée l'écran : on doit y rester, avec les nouveaux textes. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LanguageChangeTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @After
    fun restoreLanguage() {
        rule.runOnUiThread { AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList()) }
    }

    @Test
    fun staysInSettingsInTheNewLanguage() {
        val settings = rule.activity.getString(R.string.tab_settings)
        rule.waitUntilAtLeastOneExists(hasContentDescription(settings), TIMEOUT_MS)
        rule.onNode(hasContentDescription(settings)).performClick()

        var current = rule.activity.getString(R.string.language_system)
        listOf(
            AppLanguage.GERMAN_DE to "Einstellungen",
            AppLanguage.ENGLISH_GB to "Settings",
            AppLanguage.FRENCH_FR to "Paramètres"
        ).forEach { (language, title) ->
            val name = checkNotNull(language.nativeName)
            rule.onNodeWithText(current).performScrollTo().performClick()
            rule.onNodeWithText(name).performScrollTo().performClick()

            rule.waitUntilAtLeastOneExists(hasText(title), TIMEOUT_MS)
            rule.waitUntilAtLeastOneExists(hasText(name), TIMEOUT_MS)
            current = name
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
    }
}
