package com.example.glucocalculateur.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TonalColorSchemeTest {
    @Test
    fun onlySamsungFromAndroid14UsesTonalPalettes() {
        assertTrue(needsTonalColorScheme(sdk = 37, manufacturer = "samsung"))
        assertTrue(needsTonalColorScheme(sdk = 34, manufacturer = "Samsung"))
        // Avant Android 14, Material 3 lit déjà les palettes tonales.
        assertFalse(needsTonalColorScheme(sdk = 33, manufacturer = "samsung"))
        assertFalse(needsTonalColorScheme(sdk = 37, manufacturer = "Google"))
    }

    @Test
    fun withToneKeepsHueAndChangesLightness() {
        val light = Color(0xFF7A5260).withTone(94f)
        assertTrue(light.red > light.green && light.blue > light.green)
        assertTrue(light.green > 0.85f)

        val gray = Color(0xFF777777).withTone(50f)
        assertEquals(gray.red, gray.green, 0.01f)
        assertEquals(0.466f, gray.red, 0.01f)
    }
}
