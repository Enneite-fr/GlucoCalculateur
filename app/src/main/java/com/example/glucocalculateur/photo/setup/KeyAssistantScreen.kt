package com.example.glucocalculateur.photo.setup

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.glucocalculateur.BuildConfig
import com.example.glucocalculateur.R
import com.example.glucocalculateur.photo.AiClient
import com.example.glucocalculateur.photo.AiConnection
import com.example.glucocalculateur.photo.AiConnectionStore
import com.example.glucocalculateur.photo.AiErrorCard
import com.example.glucocalculateur.photo.AiFailure
import com.example.glucocalculateur.photo.AiFix
import com.example.glucocalculateur.photo.AiGuideStep
import com.example.glucocalculateur.photo.AiProvider
import com.example.glucocalculateur.photo.PlateAnalysisException
import com.example.glucocalculateur.photo.SetupProgress
import com.example.glucocalculateur.photo.callService
import com.example.glucocalculateur.ui.theme.Dimens
import kotlinx.coroutines.launch

private sealed interface Step {
    data object WhatIsAKey : Step
    data class Guide(val step: AiGuideStep) : Step
    data object ProductId : Step
    data object PasteKey : Step
}

/** Création du compte, puis numéro de produit s'il en faut un, puis clé. */
private fun stepsOf(provider: AiProvider): List<Step> = buildList {
    add(Step.WhatIsAKey)
    val guides = provider.steps.map { Step.Guide(it) }
    addAll(guides.dropLast(1))
    if (provider.needsProductId) add(Step.ProductId)
    addAll(guides.takeLast(1))
    add(Step.PasteKey)
}

/** Assistant : une action par écran. L'étape est mémorisée pour reprendre après un passage dans le navigateur. */
@Composable
internal fun KeyAssistantScreen(
    store: AiConnectionStore,
    provider: AiProvider,
    atKey: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    val steps = remember(provider) { stepsOf(provider) }
    var index by rememberSaveable(provider) {
        val saved = store.progress?.takeIf { it.provider == provider }?.step ?: 0
        mutableIntStateOf(if (atKey) steps.lastIndex else saved.coerceIn(0, steps.lastIndex))
    }
    var connected by rememberSaveable(provider) { mutableStateOf(false) }
    val name = provider.label.orEmpty()
    LaunchedEffect(index, connected) { store.progress = if (connected) null else SetupProgress(provider, index) }

    if (connected) {
        SetupScaffold(title = name, onBack = onClose, onClose = null) {
            Heading(stringResource(R.string.ai_ready_title))
            Text(stringResource(R.string.ai_ready_text, name))
            Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ai_done)) }
        }
        return
    }

    SetupScaffold(title = name, onBack = { if (index > 0) index-- else onBack() }, onClose = onClose) {
        Text(stringResource(R.string.ai_step_count, index + 1, steps.size), style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(progress = { (index + 1f) / steps.size }, modifier = Modifier.fillMaxWidth())
        val next = { index = (index + 1).coerceAtMost(steps.lastIndex) }
        when (val step = steps[index]) {
            Step.WhatIsAKey -> {
                Heading(stringResource(R.string.ai_key_what_title))
                Text(stringResource(R.string.ai_key_what_text))
                Button(onClick = next, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ai_continue)) }
            }
            is Step.Guide -> GuideStep(step.step, next)
            Step.ProductId -> ProductIdStep(store, provider, next)
            Step.PasteKey -> PasteKeyStep(store, provider, onHelp = { index = 0 }, onConnected = { connected = true })
        }
    }
}

@Composable
private fun ColumnScope.GuideStep(step: AiGuideStep, onNext: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Heading(stringResource(step.title))
    Text(stringResource(step.text))
    Capture(step.capture)
    Button(onClick = { runCatching { uriHandler.openUri(step.url) } }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.ai_open_page))
    }
    TextButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ai_step_done)) }
}

/** Illustration de l'étape. Son absence ne se voit que dans les versions de préparation. */
@Composable
private fun Capture(drawable: Int?) {
    if (drawable != null) {
        Image(painterResource(drawable), contentDescription = null, modifier = Modifier.fillMaxWidth())
    } else if (BuildConfig.EMPLACEMENTS_CAPTURES) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center
        ) { Text(stringResource(R.string.ai_capture_missing)) }
    }
}

@Composable
private fun ColumnScope.ProductIdStep(store: AiConnectionStore, provider: AiProvider, onNext: () -> Unit) {
    var id by rememberSaveable { mutableStateOf(store.productId(provider)) }
    val valid = provider.urlFor(id) != null
    Heading(stringResource(R.string.ai_product_id_title))
    Text(stringResource(R.string.ai_product_id_hint))
    provider.accountUrl?.let { OpenPageButton(it) }
    OutlinedTextField(
        value = id,
        onValueChange = { id = it },
        label = { Text(stringResource(R.string.ai_product_id)) },
        isError = id.isNotBlank() && !valid,
        supportingText = { if (id.isNotBlank() && !valid) Text(stringResource(R.string.ai_product_id_invalid)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        enabled = valid,
        onClick = {
            store.saveProductId(provider, id)
            onNext()
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text(stringResource(R.string.ai_continue)) }
}

/** La clé n'est lue dans le presse-papiers que sur demande, puis testée et enregistrée chiffrée. */
@Composable
private fun ColumnScope.PasteKeyStep(
    store: AiConnectionStore,
    provider: AiProvider,
    onHelp: () -> Unit,
    onConnected: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val name = provider.label.orEmpty()
    var typing by rememberSaveable { mutableStateOf(false) }
    // Jamais dans l'état enregistré de l'écran, qu'Android peut écrire en clair.
    var key by remember { mutableStateOf("") }
    var emptyClipboard by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<AiFailure?>(null) }
    var choosingModel by remember { mutableStateOf(false) }

    fun connection(model: String): AiConnection {
        val url = if (provider.needsProductId) provider.urlFor(store.productId(provider)).orEmpty() else provider.baseUrl
        return AiConnection(provider, url, key, model)
    }

    fun test(chosenModel: String = store.find(provider)?.model ?: provider.defaultModel) {
        testing = true
        failure = null
        scope.launch {
            try {
                val ready = callService(context) {
                    val model = chosenModel.ifEmpty { AiClient(connection(""), readTimeoutMillis = 30_000).suggestModel().orEmpty() }
                    connection(model).also { if (model.isNotEmpty()) AiClient(it, readTimeoutMillis = 60_000).test() }
                }
                if (ready.model.isEmpty()) {
                    choosingModel = true
                } else {
                    store.save(ready)
                    onConnected()
                }
            } catch (e: PlateAnalysisException) {
                failure = AiFailure(e)
            } finally {
                testing = false
            }
        }
    }

    fun paste() {
        key = clipboard.getText()?.text?.trim().orEmpty()
        emptyClipboard = key.isEmpty()
        if (key.isNotEmpty()) test()
    }

    Heading(stringResource(R.string.ai_paste_title))
    Text(stringResource(R.string.ai_paste_text, name))
    if (typing) {
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text(stringResource(R.string.ai_key)) },
            supportingText = { Text(stringResource(R.string.ai_key_hint)) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            enabled = key.isNotBlank() && !testing,
            onClick = {
                key = key.trim()
                test()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.ai_test_key)) }
    } else {
        Button(onClick = ::paste, enabled = !testing, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.ai_paste_button))
        }
        TextButton(onClick = { typing = true }, enabled = !testing, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.ai_type_key))
        }
    }
    if (emptyClipboard && !typing) {
        Text(stringResource(R.string.ai_clipboard_empty), color = MaterialTheme.colorScheme.error)
    }
    if (testing) {
        Text(stringResource(R.string.ai_testing))
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    failure?.let { current ->
        AiErrorCard(current, provider, onFix = { fix ->
            when (fix) {
                AiFix.RETRY -> test()
                AiFix.PASTE_KEY -> if (typing) failure = null else paste()
                AiFix.OPEN_ACCOUNT -> provider.accountUrl?.let { runCatching { uriHandler.openUri(it) } }
                AiFix.SEE_HELP -> onHelp()
                AiFix.CHOOSE_MODEL -> choosingModel = true
            }
        })
    }
    if (choosingModel) {
        ModelDialog(
            connection = connection(""),
            onPick = {
                choosingModel = false
                test(it)
            },
            onDismiss = { choosingModel = false }
        )
    }
}
