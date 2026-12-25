package com.example.glucocalculateur.photo.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.glucocalculateur.R
import com.example.glucocalculateur.photo.AiProvider
import com.example.glucocalculateur.photo.GeminiNano
import com.example.glucocalculateur.ui.currentLocale
import com.example.glucocalculateur.ui.theme.Dimens
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Accueil. [onTry] est nul quand aucun essai sans clé n'est proposé. */
@Composable
internal fun WelcomeScreen(
    onTry: (() -> Unit)?,
    onConnect: () -> Unit,
    onAdvanced: () -> Unit,
    onSkip: () -> Unit,
    onBack: () -> Unit
) {
    SetupScaffold(title = stringResource(R.string.ai_section), onBack = onBack, onClose = null) {
        Heading(stringResource(R.string.ai_welcome_title))
        Text(stringResource(R.string.ai_welcome_text))
        Button(onClick = onConnect, modifier = Modifier.fillMaxWidth().padding(top = Dimens.spaceM)) {
            Text(stringResource(R.string.ai_welcome_connect))
        }
        Hint(stringResource(R.string.ai_welcome_connect_hint))
        if (onTry != null) {
            OutlinedButton(onClick = onTry, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ai_welcome_try)) }
            Hint(stringResource(R.string.ai_welcome_try_hint))
        }
        TextButton(onClick = onAdvanced, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ai_advanced)) }
        TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ai_welcome_skip)) }
    }
}

/** Services européens accompagnés pas à pas, du plus simple au plus exigeant. */
@Composable
internal fun ProviderPickerScreen(onPick: (AiProvider) -> Unit, onBack: () -> Unit, onClose: () -> Unit) {
    SetupScaffold(title = stringResource(R.string.ai_picker_title), onBack = onBack, onClose = onClose) {
        AiProvider.inGroup(AiProvider.Group.GUIDED).forEach { ProviderCard(it, onPick) }
        ReviewDate()
    }
}

@Composable
internal fun AdvancedScreen(onPick: (AiProvider) -> Unit, onBack: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val nano = remember { GeminiNano.mayBeAvailable(context) }
    SetupScaffold(title = stringResource(R.string.ai_advanced), onBack = onBack, onClose = onClose) {
        Section(stringResource(R.string.ai_group_europe))
        AiProvider.inGroup(AiProvider.Group.ADVANCED).forEach { ProviderCard(it, onPick) }
        if (nano) {
            Section(stringResource(R.string.ai_group_device))
            AiProvider.inGroup(AiProvider.Group.ON_DEVICE).forEach { ProviderCard(it, onPick) }
        }
        Section(stringResource(R.string.ai_group_outside_europe))
        AiProvider.inGroup(AiProvider.Group.OUTSIDE_EUROPE).forEach { ProviderCard(it, onPick) }
        ReviewDate()
    }
}

@Composable
private fun ProviderCard(provider: AiProvider, onPick: (AiProvider) -> Unit) {
    var expanded by rememberSaveable(provider) { mutableStateOf(false) }
    val name = provider.label ?: stringResource(R.string.ai_custom)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.spaceL), verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.spaceM)) {
                Monogram(name)
                Column {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    provider.country?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
                }
            }
            if (provider.steps.isNotEmpty()) {
                Text(stringResource(provider.level.label), style = MaterialTheme.typography.labelLarge)
            }
            Text(stringResource(provider.cost), style = MaterialTheme.typography.bodyMedium)
            if (expanded) {
                Text(stringResource(provider.privacy), style = MaterialTheme.typography.bodyMedium)
                provider.privacyUrl?.let { OpenPageButton(it, stringResource(R.string.ai_privacy_policy)) }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val more = stringResource(if (expanded) R.string.ai_less else R.string.ai_more)
                val choose = stringResource(R.string.ai_choose)
                // Le nom du service est ajouté pour TalkBack : tous les boutons ont le même texte.
                TextButton(onClick = { expanded = !expanded }, Modifier.semantics { contentDescription = "$more, $name" }) { Text(more) }
                Button(onClick = { onPick(provider) }, Modifier.semantics { contentDescription = "$choose, $name" }) { Text(choose) }
            }
        }
    }
}

/** Initiale du service, à la place d'un logo dont l'usage n'est pas confirmé. */
@Composable
private fun Monogram(name: String) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        Text(name.take(1), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
private fun ReviewDate() {
    val date = LocalDate.parse(AiProvider.CHECKED_ON)
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(currentLocale()))
    Hint(stringResource(R.string.ai_checked_on, date))
}

@Composable
internal fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
