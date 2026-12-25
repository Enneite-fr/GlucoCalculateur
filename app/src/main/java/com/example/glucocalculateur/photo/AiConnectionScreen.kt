package com.example.glucocalculateur.photo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.glucocalculateur.R
import com.example.glucocalculateur.ui.screens.photoErrorMessage
import com.example.glucocalculateur.ui.theme.Dimens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Choix du service, de la clé et du modèle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiConnectionScreen(store: AiConnectionStore, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val initial = remember { store.active.value }
    var provider by rememberSaveable { mutableStateOf(initial?.provider ?: AiProvider.GEMINI) }
    var address by rememberSaveable { mutableStateOf(store.find(AiProvider.CUSTOM)?.baseUrl.orEmpty()) }
    var model by rememberSaveable { mutableStateOf(initial?.model ?: provider.defaultModel) }
    // Jamais dans l'état enregistré de l'écran, qu'Android peut écrire en clair.
    var key by remember { mutableStateOf(store.find(provider)?.apiKey.orEmpty()) }
    var models by remember { mutableStateOf<List<String>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<PlateAnalysisException?>(null) }

    val custom = provider == AiProvider.CUSTOM
    val checked = if (custom) AiAddress.check(address) else AiAddress.Result.Valid(provider.baseUrl)
    val reachable = (checked as? AiAddress.Result.Valid)
        ?.takeIf { custom || key.isNotBlank() }
        ?.let { AiConnection(provider, it.baseUrl, key.trim(), model.trim()) }

    fun select(choice: AiProvider) {
        val saved = store.find(choice)
        provider = choice
        key = saved?.apiKey.orEmpty()
        model = saved?.model ?: choice.defaultModel
        error = null
    }

    BackHandler(onBack = onDone)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ai_title)) },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                    }
                }
            )
        },
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets.ime)
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceM)
        ) {
            Text(stringResource(R.string.ai_notice), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.ai_service), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Column(Modifier.selectableGroup()) {
                AiProvider.entries.forEach { choice ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Dimens.minTouchTarget)
                            .selectable(selected = provider == choice, role = Role.RadioButton, onClick = { select(choice) })
                    ) {
                        RadioButton(selected = provider == choice, onClick = null)
                        Text(choice.label ?: stringResource(R.string.ai_custom))
                    }
                }
            }
            if (custom) {
                val problem = when (checked) {
                    AiAddress.Result.Insecure -> R.string.ai_address_insecure
                    AiAddress.Result.Invalid -> R.string.ai_address_invalid.takeIf { address.isNotBlank() }
                    is AiAddress.Result.Valid -> null
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.ai_address)) },
                    isError = problem != null,
                    supportingText = { Text(stringResource(problem ?: R.string.ai_address_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                label = { Text(stringResource(if (custom) R.string.ai_key_optional else R.string.ai_key)) },
                supportingText = { Text(stringResource(R.string.ai_key_hint)) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )
            provider.keyUrl?.let { url ->
                TextButton(onClick = { runCatching { uriHandler.openUri(url) } }) { Text(stringResource(R.string.ai_get_key)) }
            }
            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text(stringResource(R.string.ai_model)) },
                supportingText = { Text(stringResource(R.string.ai_model_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(
                enabled = reachable != null && !loading,
                onClick = {
                    val target = reachable ?: return@OutlinedButton
                    loading = true
                    error = null
                    scope.launch {
                        try {
                            models = withContext(Dispatchers.IO) { AiClient(target, readTimeoutMillis = 30_000).listModels() }
                        } catch (e: PlateAnalysisException) {
                            error = e
                        } finally {
                            loading = false
                        }
                    }
                }
            ) { Text(stringResource(R.string.ai_model_list)) }
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let {
                Text(stringResource(photoErrorMessage(it.reason)), color = MaterialTheme.colorScheme.error)
                it.message?.let { detail -> Text(detail, style = MaterialTheme.typography.bodySmall) }
            }
            Button(
                enabled = reachable != null && model.isNotBlank(),
                onClick = {
                    reachable?.let(store::save)
                    onDone()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.save_btn)) }
            if (store.has(provider)) {
                TextButton(onClick = { store.forget(provider); select(provider) }) {
                    Text(stringResource(R.string.ai_disconnect), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    models?.let { list ->
        ModelDialog(list, onPick = { model = it; models = null }, onDismiss = { models = null })
    }
}

@Composable
private fun ModelDialog(models: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = models.filter { it.contains(query.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_model)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.ai_model_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (shown.isEmpty()) Text(stringResource(R.string.ai_no_model), Modifier.padding(top = Dimens.spaceM))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(shown) { id ->
                        Text(
                            id,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { onPick(id) }
                                .padding(vertical = Dimens.spaceM)
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
