package com.example.glucocalculateur.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 31)
class TonalColorSchemeInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun primaryFollowsSystemPalette() {
        assertEquals(
            Color(context.getColor(android.R.color.system_accent1_600)),
            tonalLightColorScheme(context).primary
        )
        assertEquals(
            Color(context.getColor(android.R.color.system_accent1_200)),
            tonalDarkColorScheme(context).primary
        )
    }

    @Test
    fun textStaysReadable() {
        assertReadable("Samsung clair", tonalLightColorScheme(context).withReadableText())
        assertReadable("Samsung sombre", tonalDarkColorScheme(context).withReadableText())
        assertReadable("système clair", dynamicLightColorScheme(context).withReadableText())
        assertReadable("système sombre", dynamicDarkColorScheme(context).withReadableText())
    }

    private fun assertReadable(theme: String, scheme: ColorScheme) = with(scheme) {
        val surfaces = listOf(
            background, surface, surfaceContainerLowest, surfaceContainerLow,
            surfaceContainer, surfaceContainerHigh, surfaceContainerHighest,
        )
        // Plus exigeant en thème clair, où les textes colorés paraissent délavés.
        val light = surface.luminance() > 0.5f
        val main = if (light) 15f else 11f
        val secondaryText = if (light) 11f else 9f
        val colored = if (light) 9f else 7f
        listOf(
            Triple("onSurface", onSurface, main),
            Triple("onBackground", onBackground, main),
            Triple("onSurfaceVariant", onSurfaceVariant, secondaryText),
            Triple("primary", primary, colored),
            Triple("secondary", secondary, colored),
            Triple("tertiary", tertiary, colored),
            Triple("error", error, colored),
            Triple("outline", outline, 4.5f),
        ).forEach { (name, text, min) ->
            surfaces.forEach { assertContrast("$name ($theme)", text, it, min) }
        }
        assertContrast("onSurfaceVariant sur surfaceVariant ($theme)", onSurfaceVariant, surfaceVariant, 4.5f)
        listOf(
            Triple("onPrimary", onPrimary, primary),
            Triple("onSecondary", onSecondary, secondary),
            Triple("onTertiary", onTertiary, tertiary),
            Triple("onError", onError, error),
            Triple("onPrimaryContainer", onPrimaryContainer, primaryContainer),
            Triple("onSecondaryContainer", onSecondaryContainer, secondaryContainer),
            Triple("onTertiaryContainer", onTertiaryContainer, tertiaryContainer),
            Triple("onErrorContainer", onErrorContainer, errorContainer),
            Triple("inverseOnSurface", inverseOnSurface, inverseSurface),
            Triple("inversePrimary", inversePrimary, inverseSurface),
        ).forEach { (name, text, container) -> assertContrast("$name ($theme)", text, container, 7f) }
    }

    private fun assertContrast(name: String, text: Color, background: Color, min: Float) {
        val ratio = contrast(text, background)
        // Sur les fonds les plus soutenus, même du noir ou du blanc peut rester sous le seuil.
        val isStrongest = (text == Color.Black || text == Color.White) && ratio >= 7f
        assertTrue("$name : contraste de $ratio au lieu de $min", ratio >= min || isStrongest)
    }
}
