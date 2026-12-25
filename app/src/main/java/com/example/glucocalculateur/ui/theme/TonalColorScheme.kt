package com.example.glucocalculateur.ui.theme

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces

/*
 * À partir d'Android 14, Material 3 lit les couleurs par rôle (system_primary_light, etc.).
 * Sur les Samsung, One UI peut laisser ces rôles à leur valeur d'origine et ne mettre à jour que
 * les palettes tonales (system_accent1_600, etc.) : l'application garde alors toujours les mêmes
 * couleurs. On y reconstruit donc le thème à partir des palettes, avec les mêmes tons que
 * Material 3 sous Android 12 et 13.
 */

/** Vrai si le thème doit être construit à partir des palettes tonales plutôt que des rôles. */
internal fun needsTonalColorScheme(
    sdk: Int = Build.VERSION.SDK_INT,
    manufacturer: String = Build.MANUFACTURER,
): Boolean = sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && manufacturer.equals("samsung", ignoreCase = true)

@RequiresApi(Build.VERSION_CODES.S)
internal fun tonalLightColorScheme(context: Context): ColorScheme =
    tonalLightColorScheme { Color(context.getColor(it)) }

/** [color] donne la couleur d'une ressource de palette (system_accent1_600, etc.). */
@RequiresApi(Build.VERSION_CODES.S)
internal fun tonalLightColorScheme(color: (Int) -> Color): ColorScheme {
    val neutral = color(android.R.color.system_neutral2_600)

    return lightColorScheme(
        primary = color(android.R.color.system_accent1_600),
        onPrimary = color(android.R.color.system_accent1_0),
        primaryContainer = color(android.R.color.system_accent1_100),
        onPrimaryContainer = color(android.R.color.system_accent1_900),
        inversePrimary = color(android.R.color.system_accent1_200),
        secondary = color(android.R.color.system_accent2_600),
        onSecondary = color(android.R.color.system_accent2_0),
        secondaryContainer = color(android.R.color.system_accent2_100),
        onSecondaryContainer = color(android.R.color.system_accent2_900),
        tertiary = color(android.R.color.system_accent3_600),
        onTertiary = color(android.R.color.system_accent3_0),
        tertiaryContainer = color(android.R.color.system_accent3_100),
        onTertiaryContainer = color(android.R.color.system_accent3_900),
        background = neutral.withTone(98f),
        onBackground = color(android.R.color.system_neutral2_900),
        surface = neutral.withTone(98f),
        onSurface = color(android.R.color.system_neutral2_900),
        surfaceVariant = color(android.R.color.system_neutral2_100),
        onSurfaceVariant = color(android.R.color.system_neutral2_700),
        surfaceTint = color(android.R.color.system_accent1_600),
        inverseSurface = color(android.R.color.system_neutral2_800),
        inverseOnSurface = color(android.R.color.system_neutral2_50),
        outline = color(android.R.color.system_neutral2_500),
        outlineVariant = color(android.R.color.system_neutral2_200),
        scrim = color(android.R.color.system_neutral2_1000),
        surfaceBright = neutral.withTone(98f),
        surfaceDim = neutral.withTone(87f),
        surfaceContainerLowest = color(android.R.color.system_neutral2_0),
        surfaceContainerLow = neutral.withTone(96f),
        surfaceContainer = neutral.withTone(94f),
        surfaceContainerHigh = neutral.withTone(92f),
        surfaceContainerHighest = color(android.R.color.system_neutral2_100),
    )
}

@RequiresApi(Build.VERSION_CODES.S)
internal fun tonalDarkColorScheme(context: Context): ColorScheme =
    tonalDarkColorScheme { Color(context.getColor(it)) }

/** [color] donne la couleur d'une ressource de palette (system_accent1_600, etc.). */
@RequiresApi(Build.VERSION_CODES.S)
internal fun tonalDarkColorScheme(color: (Int) -> Color): ColorScheme {
    val neutral = color(android.R.color.system_neutral2_600)

    return darkColorScheme(
        primary = color(android.R.color.system_accent1_200),
        onPrimary = color(android.R.color.system_accent1_800),
        primaryContainer = color(android.R.color.system_accent1_700),
        onPrimaryContainer = color(android.R.color.system_accent1_100),
        inversePrimary = color(android.R.color.system_accent1_600),
        secondary = color(android.R.color.system_accent2_200),
        onSecondary = color(android.R.color.system_accent2_800),
        secondaryContainer = color(android.R.color.system_accent2_700),
        onSecondaryContainer = color(android.R.color.system_accent2_100),
        tertiary = color(android.R.color.system_accent3_200),
        onTertiary = color(android.R.color.system_accent3_800),
        tertiaryContainer = color(android.R.color.system_accent3_700),
        onTertiaryContainer = color(android.R.color.system_accent3_100),
        background = neutral.withTone(6f),
        onBackground = color(android.R.color.system_neutral2_100),
        surface = neutral.withTone(6f),
        onSurface = color(android.R.color.system_neutral2_100),
        surfaceVariant = color(android.R.color.system_neutral2_700),
        onSurfaceVariant = color(android.R.color.system_neutral2_200),
        surfaceTint = color(android.R.color.system_accent1_200),
        inverseSurface = color(android.R.color.system_neutral2_100),
        inverseOnSurface = color(android.R.color.system_neutral2_800),
        outline = color(android.R.color.system_neutral2_400),
        outlineVariant = color(android.R.color.system_neutral2_700),
        scrim = color(android.R.color.system_neutral2_1000),
        surfaceBright = neutral.withTone(24f),
        surfaceDim = neutral.withTone(6f),
        surfaceContainerLowest = neutral.withTone(4f),
        surfaceContainerLow = color(android.R.color.system_neutral2_900),
        surfaceContainer = neutral.withTone(12f),
        surfaceContainerHigh = neutral.withTone(17f),
        surfaceContainerHighest = neutral.withTone(22f),
    )
}

/** Même teinte, avec une autre luminosité (0 = noir, 100 = blanc). */
internal fun Color.withTone(tone: Float): Color {
    val lab = convert(ColorSpaces.CieLab)
    return Color(tone, lab.component2(), lab.component3(), colorSpace = ColorSpaces.CieLab)
        .convert(ColorSpaces.Srgb)
}
