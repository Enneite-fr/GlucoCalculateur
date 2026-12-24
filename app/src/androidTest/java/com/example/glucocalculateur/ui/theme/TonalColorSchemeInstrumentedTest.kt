package com.example.glucocalculateur.ui.theme

import androidx.compose.material3.ColorScheme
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
        assertReadable("clair", tonalLightColorScheme(context))
        assertReadable("sombre", tonalDarkColorScheme(context))
    }

    private fun assertReadable(theme: String, scheme: ColorScheme) = with(scheme) {
        listOf(
            "primary" to (onPrimary to primary),
            "primaryContainer" to (onPrimaryContainer to primaryContainer),
            "secondary" to (onSecondary to secondary),
            "secondaryContainer" to (onSecondaryContainer to secondaryContainer),
            "tertiary" to (onTertiary to tertiary),
            "tertiaryContainer" to (onTertiaryContainer to tertiaryContainer),
            "background" to (onBackground to background),
            "surface" to (onSurface to surface),
            "surfaceVariant" to (onSurfaceVariant to surfaceVariant),
            "surfaceContainerLowest" to (onSurface to surfaceContainerLowest),
            "surfaceContainerHighest" to (onSurface to surfaceContainerHighest),
            "inverseSurface" to (inverseOnSurface to inverseSurface),
        ).forEach { (name, colors) ->
            val ratio = contrast(colors.first, colors.second)
            assertTrue("$name ($theme) : contraste de $ratio", ratio >= 4.5f)
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
