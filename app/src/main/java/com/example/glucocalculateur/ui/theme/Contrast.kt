package com.example.glucocalculateur.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance

/*
 * Les palettes choisies par l'utilisateur ne garantissent pas toutes des textes bien lisibles.
 * On garde leurs teintes, et on ne change que la luminosité des couleurs trop proches de leur fond.
 * Repère : 4,5 est le minimum des règles d'accessibilité WCAG (niveau AA), 7 le niveau renforcé (AAA).
 */

/** Contrastes minimaux des textes posés sur les fonds neutres. */
internal data class TextContrast(
    /** Noms des repas, des aliments, des recettes. */
    val main: Float,
    /** Heures, poids, légendes. */
    val secondary: Float,
    /** Valeurs de glucides, titres de section. */
    val colored: Float,
)

/** Sur un fond clair, un texte coloré paraît vite délavé : on y est plus exigeant. */
internal val LightTextContrast = TextContrast(main = 15f, secondary = 11f, colored = 9f)
internal val DarkTextContrast = TextContrast(main = 11f, secondary = 9f, colored = 7f)

/** Texte posé sur un fond coloré (boutons, onglet actif, valeurs de glucides). */
internal const val CONTAINER_TEXT_CONTRAST = 7f

/** Contours des champs et des boutons. */
internal const val OUTLINE_CONTRAST = 4.5f

/** Fonds neutres sur lesquels l'application et Material 3 posent du texte. */
private fun ColorScheme.textSurfaces(): List<Color> = listOf(
    background, surface, surfaceContainerLowest, surfaceContainerLow,
    surfaceContainer, surfaceContainerHigh, surfaceContainerHighest,
)

/** Même thème, dont les textes ressortent assez sur tous leurs fonds, quelle que soit la palette. */
internal fun ColorScheme.withReadableText(): ColorScheme {
    val surfaces = textSurfaces()
    val lighterText = surface.luminance() < MID_LUMINANCE
    val target = if (lighterText) DarkTextContrast else LightTextContrast
    fun Color.onSurfaces(minContrast: Float) = readableOn(surfaces, minContrast, lighterText)
    fun Color.onAccent(accent: Color) = readableOn(listOf(accent), CONTAINER_TEXT_CONTRAST, !lighterText)

    val primary = primary.onSurfaces(target.colored)
    val secondary = secondary.onSurfaces(target.colored)
    val tertiary = tertiary.onSurfaces(target.colored)
    val error = error.onSurfaces(target.colored)
    val (primaryContainer, onPrimaryContainer) = readablePair(primaryContainer, onPrimaryContainer)
    val (secondaryContainer, onSecondaryContainer) = readablePair(secondaryContainer, onSecondaryContainer)
    val (tertiaryContainer, onTertiaryContainer) = readablePair(tertiaryContainer, onTertiaryContainer)
    val (errorContainer, onErrorContainer) = readablePair(errorContainer, onErrorContainer)
    val (inverseSurface, inverseOnSurface) = readablePair(inverseSurface, inverseOnSurface)

    return copy(
        primary = primary,
        onPrimary = onPrimary.onAccent(primary),
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary.readableOn(listOf(inverseSurface), CONTAINER_TEXT_CONTRAST, !lighterText),
        secondary = secondary,
        onSecondary = onSecondary.onAccent(secondary),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary.onAccent(tertiary),
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        onBackground = onBackground.onSurfaces(target.main),
        onSurface = onSurface.onSurfaces(target.main),
        onSurfaceVariant = onSurfaceVariant.onSurfaces(target.secondary),
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        error = error,
        onError = onError.onAccent(error),
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        outline = outline.onSurfaces(OUTLINE_CONTRAST),
    )
}

/** Rapport de contraste WCAG, de 1 (couleurs identiques) à 21 (noir sur blanc). */
internal fun contrast(a: Color, b: Color): Float {
    val lumA = a.luminance()
    val lumB = b.luminance()
    return (maxOf(lumA, lumB) + 0.05f) / (minOf(lumA, lumB) + 0.05f)
}

/**
 * Éclaircit ([lighter]) ou assombrit la couleur juste assez pour atteindre [minContrast] sur tous
 * les [backgrounds]. Donne du blanc ou du noir si aucune nuance n'y suffit.
 */
internal fun Color.readableOn(backgrounds: List<Color>, minContrast: Float, lighter: Boolean): Color {
    fun Color.isReadable() = backgrounds.all {
        (luminance() > it.luminance()) == lighter && contrast(this, it) >= minContrast
    }
    if (isReadable()) return this
    val step = if (lighter) 1f else -1f
    return generateSequence(tone() + step) { it + step }
        .takeWhile { it > 0f && it < 100f }
        .map { withTone(it) }
        .firstOrNull { it.isReadable() }
        ?: if (lighter) Color.White else Color.Black
}

/**
 * Fond coloré et texte posé dessus. Le texte est ajusté en premier ; si même du blanc ou du noir
 * ne suffit pas (fond de luminosité moyenne), le fond est ajusté à son tour.
 */
private fun readablePair(container: Color, content: Color): Pair<Color, Color> {
    val lighterText = content.luminance() > container.luminance()
    val readableContent = content.readableOn(listOf(container), CONTAINER_TEXT_CONTRAST, lighterText)
    return container.readableOn(listOf(readableContent), CONTAINER_TEXT_CONTRAST, !lighterText) to readableContent
}

private fun Color.tone(): Float = convert(ColorSpaces.CieLab).component1()

/** Luminance pour laquelle le noir et le blanc ressortent autant. */
private const val MID_LUMINANCE = 0.18f
