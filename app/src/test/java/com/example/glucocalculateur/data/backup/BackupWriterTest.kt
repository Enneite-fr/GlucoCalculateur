package com.example.glucocalculateur.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDateTime

class BackupWriterTest {
    private class FakeFolder : BackupFolder {
        val files = linkedMapOf<String, ByteArray>()
        var corruptWrites = false

        override fun list() = files.keys.map { FolderFile(it, it) }
        override fun create(name: String) = FolderFile(name, name).also { files[name] = ByteArray(0) }
        override fun write(file: FolderFile, content: ByteArray) {
            files[file.id] = if (corruptWrites) content.copyOf(content.size / 2) else content
        }
        override fun read(file: FolderFile) = files.getValue(file.id)
        override fun delete(file: FolderFile) { files.remove(file.id) }
    }

    private val folder = FakeFolder()
    private val writer = BackupWriter(folder)
    private val start = LocalDateTime.of(2026, 12, 25, 14, 30, 5)

    @Test
    fun fileNameRoundTrips() {
        assertEquals("gluco-auto-2026-12-25-143005.json", BackupFileNames.nameFor(start))
        assertEquals(start, BackupFileNames.timeOf("gluco-auto-2026-12-25-143005.json"))
    }

    @Test
    fun otherFilesAreNotBackups() {
        listOf(
            "gluco-backup-2026-12-25.json",
            "gluco-auto-2026-12-25-143005 (1).json",
            "gluco-auto-2026-13-45-143005.json",
            "photo.jpg"
        ).forEach { assertNull(it, BackupFileNames.timeOf(it)) }
    }

    @Test
    fun keepsTenBackupsAndForeignFiles() {
        folder.files["gluco-backup-2020-01-01.json"] = byteArrayOf(1)
        var last: WrittenBackup? = null
        repeat(13) { day -> last = writer.write("contenu $day", start.plusDays(day.toLong()), last) }

        val backups = folder.files.keys.filter { BackupFileNames.timeOf(it) != null }
        assertEquals((3L..12L).map { BackupFileNames.nameFor(start.plusDays(it)) }, backups.sorted())
        assertTrue("gluco-backup-2020-01-01.json" in folder.files)
    }

    @Test
    fun unchangedDataIsNotWrittenAgain() {
        val first = writer.write("données", start, null)
        assertEquals(first, writer.write("données", start.plusDays(1), first))
        assertEquals(1, folder.files.size)
    }

    @Test
    fun missingBackupIsWrittenAgainEvenIfUnchanged() {
        val first = writer.write("données", start, null)
        folder.files.clear()
        writer.write("données", start.plusDays(1), first)
        assertEquals(setOf(BackupFileNames.nameFor(start.plusDays(1))), folder.files.keys)
    }

    @Test
    fun corruptedWriteIsRemovedAndKeepsOldBackups() {
        repeat(10) { writer.write("contenu $it", start.plusDays(it.toLong()), null) }
        val before = folder.files.keys.toSet()
        folder.corruptWrites = true

        assertThrows(IOException::class.java) { writer.write("nouveau", start.plusDays(20), null) }
        assertEquals(before, folder.files.keys)
    }

    @Test
    fun newBackupSurvivesAClockSetBack() {
        repeat(10) { writer.write("contenu $it", start.plusDays(it.toLong()), null) }
        val written = writer.write("nouveau", start.minusYears(1), null)
        assertTrue(written.fileName in folder.files)
        assertEquals(10, folder.files.size)
        assertFalse(BackupFileNames.nameFor(start) in folder.files)
    }
}
