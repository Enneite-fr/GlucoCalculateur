package com.example.glucocalculateur.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import kotlin.math.hypot

/*
 * Les glucides sont l'information principale de l'application : ils ont leur propre couleur, la
 * plus vive possible dans la teinte de la palette, tout en restant lisible sur les fonds du thème.
 */

internal val LocalCarbColor = staticCompositionLocalOf { Color.Unspecified }

/** Couleur des valeurs de glucides. */
val MaterialTheme.carbColor: Color
    @Composable @ReadOnlyComposable get() = LocalCarbColor.current

/** Contraste minimal des valeurs de glucides (4,5 : niveau AA des règles WCAG). */
internal const val CARB_CONTRAST = 4.5f

/** Saturation sous laquelle une palette est grise : elle n'a pas de teinte à renforcer. */
private const val GRAY_CHROMA = 0.02f

/** Teinte utilisée avec une palette grise. */
private val GrayPaletteHue = Color(0xFFE65100)

/** La nuance la plus vive de la teinte principale qui reste lisible sur tous les fonds neutres. */
internal fun ColorScheme.vividCarbColor(): Color {
    val surfaces = textSurfaces()
    val lighterText = surface.luminance() < MID_LUMINANCE
    val (a, b) = primary.hue() ?: GrayPaletteHue.hue()!!
    // En dessous de 20 % de luminosité, toutes les teintes paraissent noires.
    return (20..99).mapNotNull { mostVivid(it / 100f, a, b) }
        .filter { (color, _) ->
            surfaces.all { (color.luminance() > it.luminance()) == lighterText && contrast(color, it) >= CARB_CONTRAST }
        }
        .maxByOrNull { (_, chroma) -> chroma }
        ?.first
        ?: primary
}

/** Direction de la teinte dans l'espace Oklab, ou `null` pour un gris. */
private fun Color.hue(): Pair<Float, Float>? {
    val lab = convert(ColorSpaces.Oklab)
    val chroma = hypot(lab.component2(), lab.component3())
    return if (chroma < GRAY_CHROMA) null else lab.component2() / chroma to lab.component3() / chroma
}

/** Couleur la plus saturée affichable pour cette luminosité et cette teinte, avec sa saturation. */
private fun mostVivid(lightness: Float, a: Float, b: Float): Pair<Color, Float>? =
    (40 downTo 1).firstNotNullOfOrNull { step ->
        val chroma = step / 100f
        val color = Color(lightness, a * chroma, b * chroma, colorSpace = ColorSpaces.Oklab)
            .convert(ColorSpaces.ExtendedSrgb)
        val displayable = listOf(color.red, color.green, color.blue).all { it in 0f..1f }
        if (displayable) color.convert(ColorSpaces.Srgb) to chroma else null
    }
