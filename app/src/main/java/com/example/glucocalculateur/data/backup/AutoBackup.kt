package com.example.glucocalculateur.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.glucocalculateur.data.AppDatabase
import com.example.glucocalculateur.data.GlucoRepository
import com.example.glucocalculateur.data.io.JsonBackupCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Sauvegarde proposée à la restauration. */
data class AvailableBackup(val uri: Uri, val time: LocalDateTime)

/** Sauvegarde automatique dans un dossier : réglages, planification et exécution. */
class AutoBackup(context: Context) {
    private val context = context.applicationContext
    private val resolver = this.context.contentResolver
    private val store = AutoBackupStore.get(this.context)

    val state: StateFlow<AutoBackupState> = store.state

    /** Utilise le dossier [uri] et active la sauvegarde ; l'autorisation sur l'ancien dossier est rendue. */
    suspend fun chooseFolder(uri: Uri) = withContext(Dispatchers.IO) {
        resolver.takePersistableUriPermission(uri, PERMISSION_FLAGS)
        val name = TreeBackupFolder(resolver, uri).displayName()
        val old = state.value.folder
        store.update {
            // Autre dossier : l'état de la dernière sauvegarde ne le concerne pas.
            val base = if (it.folder == uri) it else AutoBackupState(frequency = it.frequency)
            base.copy(enabled = true, folder = uri, folderName = name)
        }
        if (old != null && old != uri) runCatching { resolver.releasePersistableUriPermission(old, PERMISSION_FLAGS) }
        schedule()
    }

    fun setEnabled(enabled: Boolean) {
        store.update { it.copy(enabled = enabled && it.folder != null) }
        schedule()
    }

    fun setFrequency(frequency: BackupFrequency) {
        store.update { it.copy(frequency = frequency) }
        schedule()
    }

    /** Aligne la tâche périodique sur les réglages. */
    private fun schedule() {
        val current = state.value
        val workManager = WorkManager.getInstance(context)
        if (!current.enabled) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(current.frequency.days, TimeUnit.DAYS)
            // La première sauvegarde est faite tout de suite, à l'activation.
            .setInitialDelay(current.frequency.days, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Sauvegarde maintenant ; renvoie l'erreur, ou `null` si la sauvegarde est à jour. */
    suspend fun run(): BackupError? = RUNNING.withLock {
        withContext(Dispatchers.IO) {
            val before = state.value
            val uri = before.folder ?: return@withContext BackupError.FOLDER_UNAVAILABLE
            val result = try {
                if (!hasPermission(uri)) throw FolderUnavailableException()
                val content = JsonBackupCodec.encode(GlucoRepository(AppDatabase.getDatabase(context)).exportBackup())
                val written = BackupWriter(TreeBackupFolder(resolver, uri))
                    .write(content, LocalDateTime.now(), before.lastBackup)
                Result.success(written)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Sauvegarde automatique impossible", e)
                Result.failure(e)
            }
            val error = result.exceptionOrNull()?.let {
                if (it is FolderUnavailableException) BackupError.FOLDER_UNAVAILABLE else BackupError.WRITE_FAILED
            }
            store.update {
                when {
                    // Dossier changé entre-temps : ce résultat ne concerne plus les réglages actuels.
                    it.folder != uri -> it
                    error != null -> it.copy(error = error)
                    else -> it.copy(
                        lastBackup = result.getOrNull(),
                        lastSuccessMillis = System.currentTimeMillis(),
                        error = null
                    )
                }
            }
            error
        }
    }

    /** Sauvegardes du dossier, de la plus récente à la plus ancienne ; `null` si le dossier est inaccessible. */
    suspend fun available(): List<AvailableBackup>? = withContext(Dispatchers.IO) {
        val uri = state.value.folder ?: return@withContext null
        val folder = TreeBackupFolder(resolver, uri)
        try {
            folder.list()
                .mapNotNull { file -> BackupFileNames.timeOf(file.name)?.let { AvailableBackup(folder.uriOf(file), it) } }
                .sortedByDescending { it.time }
        } catch (_: FolderUnavailableException) {
            null
        }
    }

    private fun hasPermission(uri: Uri): Boolean =
        resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission && it.isWritePermission }

    companion object {
        const val WORK_NAME = "auto_backup"
        private const val TAG = "AutoBackup"
        private const val PERMISSION_FLAGS =
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

        /** Une seule sauvegarde à la fois, qu'elle soit planifiée ou demandée. */
        private val RUNNING = Mutex()
    }
}

/** Tâche périodique lancée par WorkManager. */
class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val backup = AutoBackup(applicationContext)
        if (!backup.state.value.enabled) return Result.success()
        return when (backup.run()) {
            null -> Result.success()
            // Réessayer ne rendra pas l'accès au dossier : l'utilisateur doit en choisir un autre.
            BackupError.FOLDER_UNAVAILABLE -> Result.failure()
            BackupError.WRITE_FAILED -> if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
