package com.example.glucocalculateur.photo.setup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.glucocalculateur.R
import com.example.glucocalculateur.photo.AiClient
import com.example.glucocalculateur.photo.AiConnection
import com.example.glucocalculateur.photo.PlateAnalysisException
import com.example.glucocalculateur.photo.callService
import com.example.glucocalculateur.photo.titleOf
import com.example.glucocalculateur.ui.theme.Dimens

/** Écran du parcours : contenu défilant, lisible sur tablette et au-dessus du clavier. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SetupScaffold(
    title: String,
    onBack: () -> Unit,
    onClose: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (onClose != null) {
                        IconButton(onClick = onClose) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
                        }
                    }
                }
            )
        },
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets.ime)
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.screenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.spaceM),
                content = content
            )
        }
    }
}

@Composable
internal fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
}

@Composable
internal fun Section(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(top = Dimens.spaceM)
            .semantics { heading() }
    )
}

/** Ouvre [url] dans le navigateur de l'utilisateur. */
@Composable
internal fun OpenPageButton(url: String, label: String = stringResource(R.string.ai_open_page)) {
    val uriHandler = LocalUriHandler.current
    OutlinedButton(onClick = { runCatching { uriHandler.openUri(url) } }) {
        Text(label, modifier = Modifier.padding(end = Dimens.spaceS))
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
    }
}

/** Choix du modèle parmi ceux du service de [connection], ou saisie de son nom. */
@Composable
internal fun ModelDialog(connection: AiConnection, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var models by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<PlateAnalysisException?>(null) }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(connection) {
        try {
            models = callService(context) { AiClient(connection, readTimeoutMillis = 30_000).listModels() }
        } catch (e: PlateAnalysisException) {
            error = e
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_model_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
                Text(stringResource(R.string.ai_model_hint))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.ai_model_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val shown = models?.filter { it.contains(query.trim(), ignoreCase = true) }
                when {
                    error != null -> Text(stringResource(titleOf(error!!.reason)), color = MaterialTheme.colorScheme.error)
                    shown == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    shown.isEmpty() -> Text(stringResource(R.string.ai_no_model))
                    else -> LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(shown) { id ->
                            Text(
                                id,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = Dimens.minTouchTarget)
                                    .clickable(role = Role.Button) { onPick(id) }
                                    .padding(vertical = Dimens.spaceM)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = query.isNotBlank(), onClick = { onPick(query.trim()) }) {
                Text(stringResource(R.string.ai_model_use_typed))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
