package com.example.glucocalculateur.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Selon la langue, un même bouton peut être bien plus long : son texte ne doit jamais être coupé. */
@RunWith(AndroidJUnit4::class)
class ButtonPairTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun show(first: String, second: String) = rule.setContent {
        Box(Modifier.width(280.dp)) {
            ButtonPair {
                OutlinedButton(onClick = {}) { Text(first) }
                OutlinedButton(onClick = {}) { Text(second) }
            }
        }
    }

    private fun bounds(text: String) = rule.onNodeWithText(text).getUnclippedBoundsInRoot()

    @Test
    fun shortTextsStaySideBySide() {
        show("OK", "Non")

        assertEquals(bounds("OK").top, bounds("Non").top)
    }

    @Test
    fun longTextMovesToItsOwnLine() {
        show("Sichern", "Wiederherstellen starten")

        assertTrue(bounds("Wiederherstellen starten").top >= bounds("Sichern").bottom)
    }
}
