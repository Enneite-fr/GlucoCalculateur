package com.example.glucocalculateur.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.isSpecified

/**
 * Texte sur une ligne dont la taille est réduite au besoin : pour les onglets et boutons segmentés,
 * de largeur fixe alors que le mot peut être long selon la langue.
 */
@Composable
fun FittedLabel(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified
) {
    val density = LocalDensity.current
    var scale by remember(text, style, density) { mutableFloatStateOf(1f) }
    val fitted = style.copy(
        fontSize = if (style.fontSize.isSpecified) style.fontSize * scale else style.fontSize,
        letterSpacing = if (style.letterSpacing.isSpecified) style.letterSpacing * scale else style.letterSpacing
    )
    Text(
        text = text,
        modifier = modifier,
        style = fitted,
        color = color,
        maxLines = 1,
        softWrap = false,
        onTextLayout = { if (it.didOverflowWidth && scale > MIN_SCALE) scale -= SCALE_STEP }
    )
}

private const val MIN_SCALE = 0.6f
private const val SCALE_STEP = 0.05f
