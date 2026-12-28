package com.example.glucocalculateur.ui.screens

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.glucocalculateur.R
import com.example.glucocalculateur.photo.PhotoMeal
import com.example.glucocalculateur.photo.setup.SetupGoal
import com.example.glucocalculateur.ui.AppLanguage
import com.example.glucocalculateur.ui.GlucoCalculateurViewModel
import com.example.glucocalculateur.ui.ThemeMode
import com.example.glucocalculateur.ui.components.ImportExportRow
import com.example.glucocalculateur.ui.theme.Dimens
import java.time.LocalDate

private const val GITHUB_URL = "https://github.com/Enneite-fr/GlucoCalculateur"

/** Politique de confidentialité publique : la même adresse est à déclarer dans Play Console. */
private const val PRIVACY_URL = "$GITHUB_URL/blob/master/PRIVACY.md"

/** Formulaire de signalement : `.github/ISSUE_TEMPLATE/bug.md`. */
private const val ISSUE_URL = "$GITHUB_URL/issues/new?template=bug.md"
private const val PLAY_STORE_PACKAGE = "com.android.vending"
private const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id="

/** Source des aliments fournis : sa mention est exigée par la Licence Ouverte. */
private const val CIQUAL_URL = "https://ciqual.anses.fr/"
private val CSV_TYPES = arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/octet-stream")
private val JSON_TYPES = arrayOf("application/json", "text/plain", "application/octet-stream")

/** Nom de fichier d'export neutre et daté : `gluco-foods-2026-11-11.csv`. */
private fun exportFileName(kind: String, extension: String) = "gluco-$kind-${LocalDate.now()}.$extension"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: GlucoCalculateurViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val language = remember { AppLanguage.current() }
    val context = LocalContext.current
    val photoAnalyzer = remember { PhotoMeal.analyzer(context) }
    val connectedAi by photoAnalyzer.connectedTo.collectAsStateWithLifecycle()
    var connectingAi by rememberSaveable { mutableStateOf(false) }

    val exportFoods = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        uri?.let(viewModel::exportFoodsCsv)
    }
    val importFoods = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let(viewModel::importFoodsCsv)
    }
    val exportRecipes = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        uri?.let(viewModel::exportRecipesCsv)
    }
    val importRecipes = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let(viewModel::importRecipesCsv)
    }
    val exportMeals = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        uri?.let(viewModel::exportMealsCsv)
    }
    val importMeals = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let(viewModel::importMealsCsv)
    }
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let(viewModel::exportBackup)
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let(viewModel::importBackup)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(Dimens.screenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceL)
        ) {
            SettingsCard(title = stringResource(R.string.appearance_section)) {
                Text(stringResource(R.string.display_mode), style = MaterialTheme.typography.bodyMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = ThemeMode.entries.size),
                            label = {
                                Text(
                                    stringResource(
                                        when (mode) {
                                            ThemeMode.LIGHT -> R.string.theme_light
                                            ThemeMode.DARK -> R.string.theme_dark
                                            ThemeMode.AUTO -> R.string.theme_auto
                                        }
                                    )
                                )
                            }
                        )
                    }
                }
            }

            SettingsCard(title = stringResource(R.string.language_region_section)) {
                Column(modifier = Modifier.selectableGroup()) {
                    AppLanguage.entries.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = lang == language,
                                    role = Role.RadioButton,
                                    onClick = { if (lang != language) lang.apply() }
                                )
                                .padding(vertical = Dimens.spaceXs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = lang == language, onClick = null)
                            Spacer(Modifier.width(Dimens.spaceM))
                            Text(
                                lang.nativeName ?: stringResource(R.string.language_system),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
                Hint(stringResource(R.string.number_format_note))
            }

            SettingsCard(title = stringResource(R.string.ai_section)) {
                Text(
                    connectedAi?.let { stringResource(R.string.ai_connected_to, it.name) } ?: stringResource(R.string.ai_none),
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedButton(onClick = { connectingAi = true }) {
                    Text(stringResource(if (connectedAi == null) R.string.photo_connect else R.string.ai_manage))
                }
                Hint(stringResource(R.string.ai_section_hint))
            }

            AndroidBackupCard()

            FolderBackupSection(viewModel)

            SettingsCard(title = stringResource(R.string.food_csv_section)) {
                ImportExportRow(
                    onExport = { exportFoods.launch(exportFileName("foods", "csv")) },
                    onImport = { importFoods.launch(CSV_TYPES) }
                )
                Hint(stringResource(R.string.food_csv_format_hint))
            }

            SettingsCard(title = stringResource(R.string.recipe_csv_section)) {
                ImportExportRow(
                    onExport = { exportRecipes.launch(exportFileName("recipes", "csv")) },
                    onImport = { importRecipes.launch(CSV_TYPES) }
                )
                Hint(stringResource(R.string.recipe_csv_format_hint))
            }

            SettingsCard(title = stringResource(R.string.meal_csv_section)) {
                ImportExportRow(
                    onExport = { exportMeals.launch(exportFileName("meals", "csv")) },
                    onImport = { importMeals.launch(CSV_TYPES) }
                )
                Hint(stringResource(R.string.meal_csv_format_hint))
            }

            SettingsCard(title = stringResource(R.string.backup_json_section)) {
                ImportExportRow(
                    onExport = { exportBackup.launch(exportFileName("backup", "json")) },
                    onImport = { importBackup.launch(JSON_TYPES) }
                )
                Hint(stringResource(R.string.export_json_subtitle))
            }

            ReportCard()

            LegalCard()

            CreditsCard()
        }
    }

    if (connectingAi) photoAnalyzer.ConnectionScreen(SetupGoal.CONNECT) { connectingAi = false }
}

/** Le Play Store n'accepte un commentaire que des personnes qui y ont installé l'application : le bouton leur est réservé. */
@Composable
private fun ReportCard() {
    val context = LocalContext.current
    val fromPlayStore = remember { installerOf(context) == PLAY_STORE_PACKAGE }
    SettingsCard(title = stringResource(R.string.report_section)) {
        Text(
            stringResource(if (fromPlayStore) R.string.report_text_play else R.string.report_text),
            style = MaterialTheme.typography.bodyMedium
        )
        LinkButton(label = stringResource(R.string.report_github), url = ISSUE_URL)
        if (fromPlayStore) {
            LinkButton(label = stringResource(R.string.report_play), url = PLAY_STORE_URL + context.packageName)
        }
        Hint(stringResource(R.string.report_public_hint))
    }
}

private fun installerOf(context: Context): String? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getInstallerPackageName(context.packageName)
    }
}.getOrNull()

/** Avertissement médical et politique de confidentialité, exigés dans l'application par Google Play. */
@Composable
private fun LegalCard() {
    SettingsCard(title = stringResource(R.string.legal_section)) {
        Text(stringResource(R.string.medical_disclaimer), style = MaterialTheme.typography.bodyMedium)
        HorizontalDivider()
        Text(stringResource(R.string.privacy_summary), style = MaterialTheme.typography.bodyMedium)
        LinkButton(label = stringResource(R.string.privacy_policy_link), url = PRIVACY_URL)
    }
}

@Composable
private fun CreditsCard() {
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }.versionName
        }.getOrNull() ?: "?"
    }
    SettingsCard(title = stringResource(R.string.credits_section)) {
        Text(stringResource(R.string.version_label, versionName), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.ai_designed_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        HorizontalDivider()
        Text(stringResource(R.string.food_data_source), style = MaterialTheme.typography.bodyMedium)
        LinkButton(label = stringResource(R.string.ciqual_link), url = CIQUAL_URL)
        HorizontalDivider()
        Text(
            stringResource(R.string.technologies_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(stringResource(R.string.technologies_list), style = MaterialTheme.typography.bodySmall)
        LinkButton(label = stringResource(R.string.github_link), url = GITHUB_URL)
    }
}

/** Ouvre [url] dans le navigateur ; sans effet si aucun n'est installé. */
@Composable
private fun LinkButton(label: String, url: String) {
    val uriHandler = LocalUriHandler.current
    TextButton(onClick = { runCatching { uriHandler.openUri(url) } }) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
        Spacer(Modifier.width(Dimens.spaceS))
        Text(label)
    }
}

@Composable
internal fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(Dimens.spaceL),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceM)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
internal fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
