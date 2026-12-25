package com.example.glucocalculateur.data.backup

import android.Manifest
import android.content.ContentResolver
import android.content.pm.ProviderInfo
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileNotFoundException
import java.time.LocalDateTime

/** Vérifie les échanges avec un fournisseur de documents, comme celui du stockage du téléphone. */
@RunWith(AndroidJUnit4::class)
class TreeBackupFolderTest {
    /** Fournisseur minimal dont la racine est un vrai dossier. */
    private class FileProvider(private val root: File) : DocumentsProvider() {
        override fun onCreate() = true
        override fun queryRoots(projection: Array<String>?) = MatrixCursor(projection ?: emptyArray())
        override fun isChildDocument(parentDocumentId: String, documentId: String) = parentDocumentId == ROOT

        private fun file(id: String) = (if (id == ROOT) root else File(root, id))
            .also { if (!it.exists()) throw FileNotFoundException(id) }

        private fun MatrixCursor.add(id: String, file: File) {
            newRow().add(Document.COLUMN_DOCUMENT_ID, id).add(Document.COLUMN_DISPLAY_NAME, file.name)
        }

        override fun queryDocument(documentId: String, projection: Array<String>?) =
            MatrixCursor(projection).apply { add(documentId, file(documentId)) }

        override fun queryChildDocuments(parentDocumentId: String, projection: Array<String>?, sortOrder: String?) =
            MatrixCursor(projection).apply { file(parentDocumentId).listFiles()!!.forEach { add(it.name, it) } }

        override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
            file(parentDocumentId)
            check(File(root, displayName).createNewFile())
            return displayName
        }

        override fun deleteDocument(documentId: String) {
            file(documentId).delete()
        }

        override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor =
            ParcelFileDescriptor.open(file(documentId), ParcelFileDescriptor.parseMode(mode))
    }

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val root = File(context.cacheDir, "sauvegardes")
    private lateinit var folder: TreeBackupFolder

    @Before
    fun setUp() {
        root.deleteRecursively()
        root.mkdirs()
        val provider = FileProvider(root)
        provider.attachInfo(context, ProviderInfo().apply {
            authority = AUTHORITY
            exported = true
            grantUriPermissions = true
            readPermission = Manifest.permission.MANAGE_DOCUMENTS
            writePermission = Manifest.permission.MANAGE_DOCUMENTS
        })
        folder = TreeBackupFolder(ContentResolver.wrap(provider), DocumentsContract.buildTreeDocumentUri(AUTHORITY, ROOT))
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun writesReadsAndRotatesRealFiles() {
        val start = LocalDateTime.of(2026, 12, 25, 14, 30, 5)
        assertEquals("sauvegardes", folder.displayName())
        repeat(12) { BackupWriter(folder).write("été $it", start.plusDays(it.toLong()), null) }

        assertEquals(10, folder.list().size)
        val newest = folder.list().maxBy { it.name }
        assertEquals("gluco-auto-2027-01-05-143005.json", newest.name)
        assertArrayEquals("été 11".toByteArray(), folder.read(newest))
    }

    @Test
    fun deletedFolderIsReportedAsUnavailable() {
        root.deleteRecursively()
        assertNull(folder.displayName())
        assertThrows(FolderUnavailableException::class.java) { folder.list() }
    }

    private companion object {
        const val AUTHORITY = "com.example.glucocalculateur.test.documents"
        const val ROOT = "root"
    }
}
