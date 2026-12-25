package com.example.glucocalculateur.ui.screens

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.glucocalculateur.R
import com.example.glucocalculateur.data.backup.AutoBackupState
import com.example.glucocalculateur.data.backup.AvailableBackup
import com.example.glucocalculateur.data.backup.BackupError
import com.example.glucocalculateur.data.backup.BackupFrequency
import com.example.glucocalculateur.data.backup.BackupWriter
import com.example.glucocalculateur.domain.DateUtils
import com.example.glucocalculateur.ui.GlucoCalculateurViewModel
import com.example.glucocalculateur.ui.rememberDateFormats
import com.example.glucocalculateur.ui.theme.Dimens

/** Le sélecteur s'ouvre sur Documents : Android refuse la racine du stockage et Téléchargements. */
private val DOCUMENTS_URI: Uri =
    DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents")

/** Explique la sauvegarde gérée par Android, que l'application ne peut ni lancer ni vérifier elle-même. */
@Composable
fun AndroidBackupCard() {
    SettingsCard(title = stringResource(R.string.android_backup_section)) {
        Text(stringResource(R.string.android_backup_text), style = MaterialTheme.typography.bodyMedium)
        Hint(stringResource(R.string.android_backup_hint))
    }
}

/** Sauvegarde automatique dans un dossier, reliée au ViewModel. */
@Composable
fun FolderBackupSection(viewModel: GlucoCalculateurViewModel) {
    val state by viewModel.autoBackup.collectAsStateWithLifecycle()
    val running by viewModel.backupRunning.collectAsStateWithLifecycle()
    var restoreOpen by rememberSaveable { mutableStateOf(false) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        uri?.let(viewModel::chooseBackupFolder)
    }

    FolderBackupCard(
        state = state,
        running = running,
        onEnabledChange = { enabled ->
            if (enabled && state.folder == null) pickFolder.launch(DOCUMENTS_URI)
            else viewModel.setAutoBackupEnabled(enabled)
        },
        onChooseFolder = { pickFolder.launch(state.folder ?: DOCUMENTS_URI) },
        onFrequencyChange = viewModel::setBackupFrequency,
        onBackupNow = viewModel::backupNow,
        onRestore = { restoreOpen = true }
    )

    if (restoreOpen) {
        // null : lecture du dossier en cours
        var backups by remember { mutableStateOf<List<AvailableBackup>?>(null) }
        LaunchedEffect(Unit) { backups = viewModel.availableBackups() }
        backups?.let { list ->
            RestoreBackupDialog(
                backups = list,
                onRestore = {
                    viewModel.importBackup(it.uri)
                    restoreOpen = false
                },
                onDismiss = { restoreOpen = false }
            )
        }
    }
}

@Composable
fun FolderBackupCard(
    state: AutoBackupState,
    running: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onChooseFolder: () -> Unit,
    onFrequencyChange: (BackupFrequency) -> Unit,
    onBackupNow: () -> Unit,
    onRestore: () -> Unit
) {
    SettingsCard(title = stringResource(R.string.folder_backup_section)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = state.enabled, role = Role.Switch, onValueChange = onEnabledChange),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.folder_backup_switch),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(Dimens.spaceM))
            Switch(checked = state.enabled, onCheckedChange = null)
        }

        if (state.folder != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Folder,
                    contentDescription = stringResource(R.string.backup_folder_label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(Dimens.spaceM))
                Text(
                    state.folderName ?: stringResource(R.string.backup_folder_label),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onChooseFolder) { Text(stringResource(R.string.change_folder)) }
            }
            if (state.enabled) FrequencyPicker(state.frequency, onFrequencyChange)
            BackupStatus(state)
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceS)) {
                OutlinedButton(
                    onClick = onBackupNow,
                    enabled = !running,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(Dimens.spaceM)
                ) { Text(stringResource(R.string.backup_now), textAlign = TextAlign.Center) }
                OutlinedButton(
                    onClick = onRestore,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(Dimens.spaceM)
                ) { Text(stringResource(R.string.restore_btn), textAlign = TextAlign.Center) }
            }
        }
        Hint(stringResource(R.string.folder_backup_hint, BackupWriter.KEPT_BACKUPS))
    }
}

@Composable
private fun FrequencyPicker(selected: BackupFrequency, onChange: (BackupFrequency) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        BackupFrequency.entries.forEachIndexed { index, frequency ->
            SegmentedButton(
                selected = selected == frequency,
                onClick = { if (selected != frequency) onChange(frequency) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = BackupFrequency.entries.size),
                label = {
                    Text(
                        stringResource(
                            when (frequency) {
                                BackupFrequency.DAILY -> R.string.backup_daily
                                BackupFrequency.WEEKLY -> R.string.backup_weekly
                            }
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun BackupStatus(state: AutoBackupState) {
    val formats = rememberDateFormats()
    state.error?.let {
        Text(
            stringResource(
                when (it) {
                    BackupError.FOLDER_UNAVAILABLE -> R.string.backup_error_folder
                    BackupError.WRITE_FAILED -> R.string.backup_error_write
                }
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
    Text(
        state.lastSuccessMillis?.let {
            stringResource(
                R.string.backup_last_success,
                formats.mediumDate(DateUtils.localDate(it)),
                formats.time(DateUtils.localTime(it))
            )
        } ?: stringResource(R.string.backup_never),
        style = MaterialTheme.typography.bodyMedium
    )
}

/** Choix de la sauvegarde à restaurer ; la restauration complète les données sans rien supprimer. */
@Composable
fun RestoreBackupDialog(
    backups: List<AvailableBackup>,
    onRestore: (AvailableBackup) -> Unit,
    onDismiss: () -> Unit
) {
    val formats = rememberDateFormats()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.restore_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceM)) {
                Text(stringResource(if (backups.isEmpty()) R.string.restore_empty else R.string.restore_explanation))
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(backups) { backup ->
                        Text(
                            stringResource(
                                R.string.backup_date_time,
                                formats.mediumDate(backup.time.toLocalDate()),
                                formats.time(backup.time.toLocalTime())
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(role = Role.Button) { onRestore(backup) }
                                .padding(vertical = Dimens.spaceM)
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
