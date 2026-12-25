package com.example.glucocalculateur.data.backup

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class BackupFrequency(val days: Long) { DAILY(1), WEEKLY(7) }

enum class BackupError { FOLDER_UNAVAILABLE, WRITE_FAILED }

/** Réglages et état de la sauvegarde automatique dans un dossier. */
data class AutoBackupState(
    val enabled: Boolean = false,
    val folder: Uri? = null,
    val folderName: String? = null,
    val frequency: BackupFrequency = BackupFrequency.DAILY,
    val lastBackup: WrittenBackup? = null,
    /** Dernière fois où la sauvegarde a été écrite, ou reconnue identique aux données. */
    val lastSuccessMillis: Long? = null,
    /** Échec de la dernière tentative, effacé au succès suivant. */
    val error: BackupError? = null
)

/**
 * Conserve [AutoBackupState] dans son propre fichier de préférences, exclu de la sauvegarde Android :
 * l'autorisation d'accès au dossier n'est pas transférée sur un autre téléphone.
 */
class AutoBackupStore private constructor(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AutoBackupState> = _state.asStateFlow()

    @Synchronized
    fun update(transform: (AutoBackupState) -> AutoBackupState) {
        val new = transform(_state.value)
        prefs.edit {
            putBoolean("enabled", new.enabled)
            putString("folder", new.folder?.toString())
            putString("folder_name", new.folderName)
            putString("frequency", new.frequency.name)
            putString("last_file", new.lastBackup?.fileName)
            putString("last_hash", new.lastBackup?.contentHash)
            putLong("last_success", new.lastSuccessMillis ?: 0L)
            putString("error", new.error?.name)
        }
        _state.value = new
    }

    private fun read(): AutoBackupState {
        val file = prefs.getString("last_file", null)
        val hash = prefs.getString("last_hash", null)
        return AutoBackupState(
            enabled = prefs.getBoolean("enabled", false),
            folder = prefs.getString("folder", null)?.toUri(),
            folderName = prefs.getString("folder_name", null),
            frequency = BackupFrequency.entries.firstOrNull { it.name == prefs.getString("frequency", null) }
                ?: BackupFrequency.DAILY,
            lastBackup = if (file != null && hash != null) WrittenBackup(file, hash) else null,
            lastSuccessMillis = prefs.getLong("last_success", 0L).takeIf { it > 0L },
            error = BackupError.entries.firstOrNull { it.name == prefs.getString("error", null) }
        )
    }

    companion object {
        /** Nom repris dans `backup_rules.xml` et `data_extraction_rules.xml`. */
        private const val PREFS_NAME = "auto_backup"

        @Volatile
        private var INSTANCE: AutoBackupStore? = null

        fun get(context: Context): AutoBackupStore = INSTANCE ?: synchronized(this) {
            INSTANCE ?: AutoBackupStore(context.applicationContext).also { INSTANCE = it }
        }
    }
}
