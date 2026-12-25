package com.example.glucocalculateur.ui.theme

import android.R.color as SystemColor
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class ContrastTest {
    @Test
    fun contrastFollowsWcag() {
        assertEquals(21f, contrast(Color.Black, Color.White), 0.05f)
        assertEquals(1f, contrast(Color.Red, Color.Red), 0.001f)
        // Valeur de référence : #767676 est le gris le plus clair lisible sur du blanc.
        assertEquals(4.54f, contrast(Color(0xFF767676), Color.White), 0.02f)
    }

    @Test
    fun readableColorIsKept() {
        assertEquals(Color.Black, Color.Black.readableOn(listOf(Color.White), 7f, lighter = false))
    }

    @Test
    fun weakColorKeepsItsHue() {
        val pink = Color(0xFFD06090).readableOn(listOf(Color.White), 7f, lighter = false)
        assertTrue(contrast(pink, Color.White) >= 7f)
        assertTrue(pink.red > pink.blue && pink.blue > pink.green)
    }

    @Test
    fun fallbackThemesAreReadable() {
        assertReadable("repli clair", LightColors.withReadableText())
        assertReadable("repli sombre", DarkColors.withReadableText())
    }

    /** Toutes les teintes, du gris au très vif, avec des tons normaux puis décalés. */
    @Test
    fun everyUserPaletteIsReadable() {
        for (hue in 0 until 360 step 30) {
            for (chroma in listOf(0f, 16f, 48f, 90f)) {
                for (shift in listOf(-10f, 0f, 10f)) {
                    val name = "teinte $hue, saturation $chroma, décalage $shift"
                    val palette = palette(hue, chroma, shift)
                    assertReadable("clair, $name", tonalLightColorScheme(palette).withReadableText())
                    assertReadable("sombre, $name", tonalDarkColorScheme(palette).withReadableText())
                }
            }
        }
    }

    /** Certains thèmes système posent du blanc sur un fond de luminosité moyenne. */
    @Test
    fun midToneContainerIsAdjusted() {
        val scheme = LightColors.copy(primaryContainer = Color(0xFF7088C0), onPrimaryContainer = Color.White)
            .withReadableText()
        assertReadable("fond moyen", scheme)
        assertEquals(Color.White, scheme.onPrimaryContainer)
    }

    @Test
    fun carbColorIsMoreVividThanPrimary() {
        for (hue in 0 until 360 step 30) {
            for (scheme in listOf(tonalLightColorScheme(palette(hue, 40f, 0f)), tonalDarkColorScheme(palette(hue, 40f, 0f)))) {
                val readable = scheme.withReadableText()
                val carbs = readable.vividCarbColor()
                assertTrue("teinte $hue : $carbs", chroma(carbs) > chroma(readable.primary))
            }
        }
    }

    @Test
    fun grayPaletteStillGetsVividCarbColor() {
        val carbs = tonalLightColorScheme(palette(0, 0f, 0f)).withReadableText().vividCarbColor()
        assertTrue("$carbs", chroma(carbs) > 0.1f)
    }

    private fun chroma(color: Color): Float =
        color.convert(ColorSpaces.Oklab).let { hypot(it.component2(), it.component3()) }

    /** Imite les palettes d'Android : le ton vaut 100 - numéro / 10 (system_accent1_600 : ton 40). */
    private fun palette(hue: Int, chroma: Float, shift: Float): (Int) -> Color = { id ->
        val (number, saturation) = when (id) {
            in accent1 -> accent1.getValue(id) to chroma
            in accent2 -> accent2.getValue(id) to chroma / 3
            in accent3 -> accent3.getValue(id) to chroma / 2
            else -> neutral2.getValue(id) to chroma / 6
        }
        val tone = if (number == 0 || number == 1000) 100f - number / 10f
        else (100f - number / 10f + shift).coerceIn(0f, 100f)
        val angle = Math.toRadians(hue.toDouble())
        Color(
            tone, (saturation * cos(angle)).toFloat(), (saturation * sin(angle)).toFloat(),
            colorSpace = ColorSpaces.CieLab
        ).convert(ColorSpaces.Srgb)
    }

    private val accent1 = mapOf(
        SystemColor.system_accent1_0 to 0,
        SystemColor.system_accent1_50 to 50,
        SystemColor.system_accent1_100 to 100,
        SystemColor.system_accent1_200 to 200,
        SystemColor.system_accent1_400 to 400,
        SystemColor.system_accent1_500 to 500,
        SystemColor.system_accent1_600 to 600,
        SystemColor.system_accent1_700 to 700,
        SystemColor.system_accent1_800 to 800,
        SystemColor.system_accent1_900 to 900,
        SystemColor.system_accent1_1000 to 1000,
    )
    private val accent2 = mapOf(
        SystemColor.system_accent2_0 to 0,
        SystemColor.system_accent2_50 to 50,
        SystemColor.system_accent2_100 to 100,
        SystemColor.system_accent2_200 to 200,
        SystemColor.system_accent2_400 to 400,
        SystemColor.system_accent2_500 to 500,
        SystemColor.system_accent2_600 to 600,
        SystemColor.system_accent2_700 to 700,
        SystemColor.system_accent2_800 to 800,
        SystemColor.system_accent2_900 to 900,
        SystemColor.system_accent2_1000 to 1000,
    )
    private val accent3 = mapOf(
        SystemColor.system_accent3_0 to 0,
        SystemColor.system_accent3_50 to 50,
        SystemColor.system_accent3_100 to 100,
        SystemColor.system_accent3_200 to 200,
        SystemColor.system_accent3_400 to 400,
        SystemColor.system_accent3_500 to 500,
        SystemColor.system_accent3_600 to 600,
        SystemColor.system_accent3_700 to 700,
        SystemColor.system_accent3_800 to 800,
        SystemColor.system_accent3_900 to 900,
        SystemColor.system_accent3_1000 to 1000,
    )
    private val neutral2 = mapOf(
        SystemColor.system_neutral2_0 to 0,
        SystemColor.system_neutral2_50 to 50,
        SystemColor.system_neutral2_100 to 100,
        SystemColor.system_neutral2_200 to 200,
        SystemColor.system_neutral2_400 to 400,
        SystemColor.system_neutral2_500 to 500,
        SystemColor.system_neutral2_600 to 600,
        SystemColor.system_neutral2_700 to 700,
        SystemColor.system_neutral2_800 to 800,
        SystemColor.system_neutral2_900 to 900,
        SystemColor.system_neutral2_1000 to 1000,
    )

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
        surfaces.forEach { assertContrast("glucides ($theme)", vividCarbColor(), it, 4.5f) }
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
