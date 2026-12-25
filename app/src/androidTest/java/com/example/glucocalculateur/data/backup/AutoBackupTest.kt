package com.example.glucocalculateur.data.backup

import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class AutoBackupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = AutoBackupStore.get(context)
    private val backup = AutoBackup(context)

    @Before
    @After
    fun reset() {
        store.update { AutoBackupState() }
        backup.setEnabled(false)
    }

    private fun scheduled(): List<WorkInfo> = WorkManager.getInstance(context)
        .getWorkInfosForUniqueWork(AutoBackup.WORK_NAME).get().filter { !it.state.isFinished }

    @Test
    fun schedulesOneTaskAndCancelsIt() {
        backup.setEnabled(true)
        assertFalse("Aucun dossier choisi", backup.state.value.enabled)
        assertEquals(0, scheduled().size)

        store.update { it.copy(folder = "content://test/tree/dossier".toUri()) }
        backup.setEnabled(true)
        backup.setFrequency(BackupFrequency.WEEKLY)
        assertEquals(TimeUnit.DAYS.toMillis(7), scheduled().single().periodicityInfo!!.repeatIntervalMillis)

        backup.setEnabled(false)
        assertEquals(0, scheduled().size)
    }

    @Test
    fun lostPermissionIsReportedAndKeepsLastSuccess() = runBlocking {
        store.update { it.copy(enabled = true, folder = "content://test/tree/dossier".toUri(), lastSuccessMillis = 1000L) }
        assertEquals(BackupError.FOLDER_UNAVAILABLE, backup.run())
        assertEquals(BackupError.FOLDER_UNAVAILABLE, backup.state.value.error)
        assertEquals(1000L, backup.state.value.lastSuccessMillis)
    }
}
