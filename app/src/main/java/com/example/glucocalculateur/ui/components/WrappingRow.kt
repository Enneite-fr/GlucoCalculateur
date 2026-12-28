package com.example.glucocalculateur.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.example.glucocalculateur.ui.theme.Dimens

/**
 * Rangée dont les éléments passent à la ligne plutôt que de couper un mot : la longueur des textes
 * varie selon la langue et la taille de police. Un élément avec `weight` partage la place restante.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WrappingRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(Dimens.spaceS),
    content: @Composable RowScope.() -> Unit
) {
    FlowRow(modifier = modifier.fillMaxWidth(), horizontalArrangement = horizontalArrangement) { content() }
}

/** Boutons de même largeur côte à côte, ou l'un sous l'autre si l'un des textes ne tient pas sur une ligne. */
@Composable
fun ButtonPair(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = Dimens.spaceS.roundToPx()
        val stackGap = Dimens.spaceXs.roundToPx()
        val width = constraints.maxWidth
        val share = (width - gap * (measurables.size - 1)) / measurables.size
        val inRow = measurables.all { it.maxIntrinsicWidth(Constraints.Infinity) <= share }
        val placeables = measurables.map { it.measure(Constraints.fixedWidth(if (inRow) share else width)) }
        val height = if (inRow) {
            placeables.maxOf { it.height }
        } else {
            placeables.sumOf { it.height } + stackGap * (placeables.size - 1)
        }
        layout(width, height) {
            var y = 0
            placeables.forEachIndexed { index, placeable ->
                if (inRow) {
                    placeable.placeRelative(index * (share + gap), (height - placeable.height) / 2)
                } else {
                    placeable.placeRelative(0, y)
                    y += placeable.height + stackGap
                }
            }
        }
    }
}
