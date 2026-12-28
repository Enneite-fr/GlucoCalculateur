package com.example.glucocalculateur.ui

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * Langue de l'application, appliquée par AppCompat (`setApplicationLocales`) : Android recrée
 * l'activité et conserve le choix (`autoStoreLocales`), sans manipulation manuelle de la configuration.
 *
 * Le pays fixe le séparateur décimal et le format des dates et des heures : « 10,5 » en Allemagne, « 10.5 »
 * en Suisse alémanique. Toute langue ajoutée ici doit l'être aussi dans `res/xml/locales_config.xml`.
 * La première entrée d'une langue sert de repli pour ses autres pays.
 */
enum class AppLanguage(val tag: String, val nativeName: String?) {
    SYSTEM("", null),
    DANISH_DK("da-DK", "Dansk (Danmark)"),
    GERMAN_DE("de-DE", "Deutsch (Deutschland)"),
    GERMAN_AT("de-AT", "Deutsch (Österreich)"),
    GERMAN_CH("de-CH", "Deutsch (Schweiz)"),
    ENGLISH_US("en-US", "English (United States)"),
    ENGLISH_GB("en-GB", "English (United Kingdom)"),
    ENGLISH_IE("en-IE", "English (Ireland)"),
    SPANISH_ES("es-ES", "Español (España)"),
    FRENCH_FR("fr-FR", "Français (France)"),
    FRENCH_BE("fr-BE", "Français (Belgique)"),
    FRENCH_CH("fr-CH", "Français (Suisse)"),
    ITALIAN_IT("it-IT", "Italiano (Italia)"),
    ITALIAN_CH("it-CH", "Italiano (Svizzera)"),
    DUTCH_NL("nl-NL", "Nederlands (Nederland)"),
    DUTCH_BE("nl-BE", "Nederlands (België)"),
    NORWEGIAN_NO("nb-NO", "Norsk bokmål (Norge)"),
    POLISH_PL("pl-PL", "Polski (Polska)"),
    PORTUGUESE_PT("pt-PT", "Português (Portugal)"),
    PORTUGUESE_BR("pt-BR", "Português (Brasil)"),
    FINNISH_FI("fi-FI", "Suomi (Suomi)"),
    SWEDISH_SE("sv-SE", "Svenska (Sverige)");

    fun apply() {
        AppCompatDelegate.setApplicationLocales(
            if (this == SYSTEM) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
        )
    }

    companion object {
        private const val LEGACY_PREFS = "settings"
        private const val LEGACY_KEY = "app_language"

        fun current(): AppLanguage {
            val locales = AppCompatDelegate.getApplicationLocales()
            val locale = if (locales.isEmpty) null else locales[0]
            if (locale == null) return SYSTEM
            val candidates = entries.filter { it != SYSTEM }
            return candidates.firstOrNull { Locale.forLanguageTag(it.tag) == Locale(locale.language, locale.country) }
                ?: candidates.firstOrNull { Locale.forLanguageTag(it.tag).language == locale.language }
                ?: SYSTEM
        }

        /** Reprend une seule fois la langue enregistrée par les versions précédentes. */
        fun migrateLegacyPreference(context: Context) {
            val prefs = context.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
            if (!prefs.contains(LEGACY_KEY)) return
            val legacy = runCatching { valueOf(prefs.getString(LEGACY_KEY, null) ?: "") }.getOrNull()
            prefs.edit { remove(LEGACY_KEY) }
            if (legacy != null && legacy != SYSTEM && AppCompatDelegate.getApplicationLocales().isEmpty) {
                legacy.apply()
            }
        }
    }
}
