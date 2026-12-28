package com.example.glucocalculateur.ui

import android.content.Context
import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.glucocalculateur.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser
import java.time.LocalDate
import java.util.Locale

/** Textes et formats obtenus sur Android pour chaque langue et pays proposés. */
@RunWith(AndroidJUnit4::class)
class AppLanguageTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val languages = AppLanguage.entries - AppLanguage.SYSTEM

    private fun AppLanguage.locale(): Locale = Locale.forLanguageTag(tag)

    private fun AppLanguage.text(id: Int): String {
        val configuration = Configuration(context.resources.configuration).apply { setLocale(locale()) }
        return context.createConfigurationContext(configuration).getString(id)
    }

    @Test
    fun decimalSeparatorFollowsCountry() {
        val withPoint = languages.filter { Formatter.formatNumber(10.5, it.locale()) == "10.5" }
        val withComma = languages.filter { Formatter.formatNumber(10.5, it.locale()) == "10,5" }

        assertEquals(
            setOf(
                AppLanguage.ENGLISH_US, AppLanguage.ENGLISH_GB, AppLanguage.ENGLISH_IE,
                AppLanguage.GERMAN_CH, AppLanguage.ITALIAN_CH
            ),
            withPoint.toSet()
        )
        assertEquals(languages.toSet() - withPoint.toSet(), withComma.toSet())
    }

    @Test
    fun datesAndTimesFollowCountry() {
        val date = LocalDate.of(2026, 12, 28)
        fun medium(language: AppLanguage) = DateFormats(language.locale(), is24Hour = true).mediumDate(date)

        assertEquals("28.12.2026", medium(AppLanguage.GERMAN_DE))
        assertEquals("28 dic 2026", medium(AppLanguage.ITALIAN_IT))
        assertEquals("Dec 28, 2026", medium(AppLanguage.ENGLISH_US))
        assertEquals("28 Dec 2026", medium(AppLanguage.ENGLISH_GB))

        // « j » : cycle de 12 ou 24 heures habituel du pays.
        val twelveHours = languages.filter { 'h' in DateFormat.getBestDateTimePattern(it.locale(), "jm") }
        assertEquals(listOf(AppLanguage.ENGLISH_US), twelveHours)
    }

    @Test
    fun textsFollowLanguageAndRegionalSpelling() {
        assertEquals("Meals", AppLanguage.ENGLISH_US.text(R.string.tab_meals))
        assertEquals("Repas", AppLanguage.FRENCH_BE.text(R.string.tab_meals))
        assertEquals("Mahlzeiten", AppLanguage.GERMAN_AT.text(R.string.tab_meals))
        assertEquals("Comidas", AppLanguage.SPANISH_ES.text(R.string.tab_meals))
        assertEquals("Pasti", AppLanguage.ITALIAN_CH.text(R.string.tab_meals))
        assertEquals("Maaltijden", AppLanguage.DUTCH_BE.text(R.string.tab_meals))
        assertEquals("Måltider", AppLanguage.DANISH_DK.text(R.string.tab_meals))
        assertEquals("Oppskrifter", AppLanguage.NORWEGIAN_NO.text(R.string.tab_recipes))
        assertEquals("Recept", AppLanguage.SWEDISH_SE.text(R.string.tab_recipes))
        assertEquals("Ateriat", AppLanguage.FINNISH_FI.text(R.string.tab_meals))
        assertEquals("Posiłki", AppLanguage.POLISH_PL.text(R.string.tab_meals))

        assertEquals("Schließen", AppLanguage.GERMAN_DE.text(R.string.close))
        assertEquals("Schliessen", AppLanguage.GERMAN_CH.text(R.string.close))
        assertEquals("Analyze a photo", AppLanguage.ENGLISH_US.text(R.string.photo_analyze))
        assertEquals("Analyse a photo", AppLanguage.ENGLISH_GB.text(R.string.photo_analyze))
        assertEquals("Analyse a photo", AppLanguage.ENGLISH_IE.text(R.string.photo_analyze))
        assertEquals("Guardar", AppLanguage.PORTUGUESE_PT.text(R.string.save_btn))
        assertEquals("Salvar", AppLanguage.PORTUGUESE_BR.text(R.string.save_btn))
    }

    /** Le polonais accorde le nom selon le nombre : 1, puis 2 à 4, puis 5 et plus. */
    @Test
    fun polishPluralsFollowTheCount() {
        val configuration = Configuration(context.resources.configuration)
            .apply { setLocale(AppLanguage.POLISH_PL.locale()) }
        val resources = context.createConfigurationContext(configuration).resources
        fun count(n: Int) = resources.getQuantityString(R.plurals.ingredients_count, n, n)

        assertEquals("1 składnik", count(1))
        assertEquals("3 składniki", count(3))
        assertEquals("5 składników", count(5))
        assertEquals("22 składniki", count(22))
    }

    /** Les réglages d'Android doivent proposer les mêmes langues que l'application. */
    @Test
    fun systemSettingsOfferTheSameLanguages() {
        val tags = mutableListOf<String>()
        context.resources.getXml(R.xml.locales_config).use { parser ->
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "locale") {
                    tags += parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name")
                }
            }
        }
        assertEquals(languages.map { it.tag }, tags)
    }
}
