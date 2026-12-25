package com.example.glucocalculateur.photo.setup

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.glucocalculateur.R
import com.example.glucocalculateur.photo.AiAddress
import com.example.glucocalculateur.photo.AiClient
import com.example.glucocalculateur.photo.AiConnection
import com.example.glucocalculateur.photo.AiConnectionStore
import com.example.glucocalculateur.photo.AiErrorCard
import com.example.glucocalculateur.photo.AiFailure
import com.example.glucocalculateur.photo.AiFix
import com.example.glucocalculateur.photo.AiProvider
import com.example.glucocalculateur.photo.GeminiNano
import com.example.glucocalculateur.photo.PlateAnalysisException
import com.example.glucocalculateur.photo.callService
import com.example.glucocalculateur.ui.components.ConfirmDeleteDialog
import kotlinx.coroutines.launch

/** Service personnalisé : adresse, clé facultative et modèle. HTTP n'est accepté que sur le réseau local. */
@Composable
internal fun CustomServiceScreen(store: AiConnectionStore, onBack: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved = remember { store.find(AiProvider.CUSTOM) }
    var address by rememberSaveable { mutableStateOf(saved?.baseUrl.orEmpty()) }
    var model by rememberSaveable { mutableStateOf(saved?.model.orEmpty()) }
    // Jamais dans l'état enregistré de l'écran, qu'Android peut écrire en clair.
    var key by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<AiFailure?>(null) }
    var choosingModel by remember { mutableStateOf(false) }

    val checked = AiAddress.check(address)
    val baseUrl = (checked as? AiAddress.Result.Valid)?.baseUrl
    // La clé enregistrée ne sert que pour l'adresse à laquelle elle a été donnée.
    val keepsKey = !saved?.apiKey.isNullOrEmpty() && saved?.baseUrl == baseUrl
    val connection = baseUrl?.let {
        AiConnection(AiProvider.CUSTOM, it, key.trim().ifEmpty { if (keepsKey) saved!!.apiKey else "" }, model.trim())
    }

    fun test() {
        val target = connection ?: return
        testing = true
        failure = null
        scope.launch {
            try {
                callService(context) { AiClient(target).test() }
                store.save(target)
                store.progress = null
                onDone()
            } catch (e: PlateAnalysisException) {
                failure = AiFailure(e)
            } finally {
                testing = false
            }
        }
    }

    SetupScaffold(title = stringResource(R.string.ai_custom), onBack = onBack, onClose = null) {
        Text(stringResource(R.string.ai_custom_text))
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
        if (baseUrl?.startsWith("http://", ignoreCase = true) == true) {
            Text(stringResource(R.string.ai_http_warning), color = MaterialTheme.colorScheme.error)
        }
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text(stringResource(R.string.ai_key_optional)) },
            supportingText = { Text(stringResource(if (keepsKey) R.string.ai_key_kept else R.string.ai_key_hint)) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            label = { Text(stringResource(R.string.ai_model)) },
            supportingText = { Text(stringResource(R.string.ai_model_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(enabled = connection != null && !testing, onClick = { choosingModel = true }) {
            Text(stringResource(R.string.ai_model_list))
        }
        if (testing) LinearProgressIndicator(Modifier.fillMaxWidth())
        failure?.let { current ->
            AiErrorCard(current, AiProvider.CUSTOM, onFix = { fix ->
                when (fix) {
                    AiFix.CHOOSE_MODEL -> choosingModel = true
                    // Le champ de la clé est juste au-dessus.
                    AiFix.PASTE_KEY -> {
                        key = ""
                        failure = null
                    }
                    else -> test()
                }
            })
        }
        Button(
            enabled = connection != null && model.isNotBlank() && !testing,
            onClick = ::test,
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.ai_test_and_save)) }
    }
    if (choosingModel && connection != null) {
        ModelDialog(
            connection = connection,
            onPick = {
                model = it
                choosingModel = false
            },
            onDismiss = { choosingModel = false }
        )
    }
}

/** Gemini Nano : ML Kit ne démarre, et ne peut donc rien envoyer à Google, qu'une fois l'avertissement accepté. */
@Composable
internal fun NanoScreen(store: AiConnectionStore, onBack: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val connection = remember { AiConnection(AiProvider.GEMINI_NANO, baseUrl = "", apiKey = "", model = "") }
    var accepted by remember { mutableStateOf(store.hasConsent(connection)) }
    var status by remember { mutableStateOf<GeminiNano.Status?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var failure by remember { mutableStateOf<AiFailure?>(null) }

    LaunchedEffect(accepted) { if (accepted) status = GeminiNano.status(context) }

    fun download() {
        downloading = true
        failure = null
        scope.launch {
            try {
                GeminiNano.download(context).collect { progress = it }
                status = GeminiNano.Status.READY
            } catch (e: PlateAnalysisException) {
                failure = AiFailure(e)
            } finally {
                downloading = false
            }
        }
    }

    SetupScaffold(title = "Gemini Nano", onBack = onBack, onClose = null) {
        Text(stringResource(R.string.ai_privacy_nano))
        when {
            !accepted -> Unit
            status == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            status == GeminiNano.Status.UNAVAILABLE -> {
                Text(stringResource(R.string.ai_nano_unavailable), color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = { store.forget(AiProvider.GEMINI_NANO); onBack() }) { Text(stringResource(R.string.ai_nano_give_up)) }
            }
            status == GeminiNano.Status.DOWNLOADABLE ->
                Button(onClick = ::download, enabled = !downloading, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.ai_nano_download))
                }
            else -> Button(
                onClick = {
                    store.save(connection)
                    store.progress = null
                    onDone()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.ai_nano_use)) }
        }
        if (downloading) {
            progress?.let { value -> LinearProgressIndicator(progress = { value }, modifier = Modifier.fillMaxWidth()) }
                ?: LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        failure?.let { AiErrorCard(it, AiProvider.GEMINI_NANO, onFix = { download() }) }
    }

    if (!accepted) {
        NanoWarning(
            onAccept = {
                store.giveConsent(connection)
                accepted = true
            },
            onDismiss = onBack
        )
    }
}

@Composable
internal fun NanoWarning(onAccept: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_nano_warning_title)) },
        text = { Text(stringResource(R.string.ai_nano_warning)) },
        confirmButton = { TextButton(onClick = onAccept) { Text(stringResource(R.string.ai_nano_accept)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

/** IA connectée : tester, changer ou supprimer. La clé enregistrée n'est jamais réaffichée. */
@Composable
internal fun ManageScreen(
    store: AiConnectionStore,
    choosingModel: Boolean,
    onChangeKey: (AiProvider) -> Unit,
    onHelp: (AiProvider) -> Unit,
    onChangeService: () -> Unit,
    onForgotten: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val active by store.active.collectAsStateWithLifecycle()
    val connection = active ?: return
    val provider = connection.provider
    val onDevice = provider == AiProvider.GEMINI_NANO
    var modelDialog by rememberSaveable { mutableStateOf(choosingModel && !onDevice) }
    var testing by remember { mutableStateOf(false) }
    var works by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<AiFailure?>(null) }
    var confirmForget by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    fun test() {
        testing = true
        works = false
        failure = null
        scope.launch {
            try {
                callService(context) { AiClient(connection, readTimeoutMillis = 60_000).test() }
                works = true
            } catch (e: PlateAnalysisException) {
                failure = AiFailure(e)
            } finally {
                testing = false
            }
        }
    }

    SetupScaffold(title = stringResource(R.string.ai_section), onBack = onDone, onClose = null) {
        Heading(connection.displayName)
        provider.country?.let { Text(stringResource(it)) }
        if (onDevice) {
            Text(stringResource(R.string.ai_privacy_nano))
        } else {
            if (connection.apiKey.isNotEmpty()) Text(stringResource(R.string.ai_key_masked))
            Text(stringResource(R.string.ai_model_current, connection.model))
            Button(onClick = ::test, enabled = !testing, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ai_test_connection))
            }
            if (testing) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (works) Text(stringResource(R.string.ai_test_ok), color = MaterialTheme.colorScheme.primary)
            failure?.let { current ->
                AiErrorCard(current, provider, onFix = { fix ->
                    when (fix) {
                        AiFix.RETRY -> test()
                        AiFix.PASTE_KEY -> onChangeKey(provider)
                        AiFix.OPEN_ACCOUNT -> provider.accountUrl?.let { runCatching { uriHandler.openUri(it) } }
                        AiFix.SEE_HELP -> onHelp(provider)
                        AiFix.CHOOSE_MODEL -> modelDialog = true
                    }
                })
            }
            OutlinedButton(onClick = { modelDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ai_fix_choose_model))
            }
            if (provider.needsKey || provider == AiProvider.CUSTOM) {
                OutlinedButton(onClick = { onChangeKey(provider) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(if (provider == AiProvider.CUSTOM) R.string.ai_edit_custom else R.string.ai_change_key))
                }
            }
        }
        OutlinedButton(onClick = onChangeService, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.ai_change_service))
        }
        TextButton(onClick = { confirmForget = true }) {
            Text(
                stringResource(if (onDevice) R.string.ai_stop_using else R.string.ai_disconnect),
                color = MaterialTheme.colorScheme.error
            )
        }
        TextButton(onClick = { confirmClear = true }) {
            Text(stringResource(R.string.ai_clear), color = MaterialTheme.colorScheme.error)
        }
        Hint(stringResource(R.string.ai_nothing_kept))
    }

    if (modelDialog) {
        ModelDialog(
            connection = connection,
            onPick = {
                store.save(connection.copy(model = it))
                works = false
                failure = null
                modelDialog = false
            },
            onDismiss = { modelDialog = false }
        )
    }
    if (confirmForget) {
        ConfirmDeleteDialog(
            title = stringResource(if (onDevice) R.string.ai_stop_using else R.string.ai_disconnect),
            message = stringResource(R.string.ai_disconnect_message, connection.displayName),
            onConfirm = {
                store.forget(provider)
                onForgotten()
            },
            onDismiss = { confirmForget = false }
        )
    }
    if (confirmClear) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.ai_clear),
            message = stringResource(R.string.ai_clear_message),
            onConfirm = {
                store.clear()
                onForgotten()
            },
            onDismiss = { confirmClear = false }
        )
    }
}
