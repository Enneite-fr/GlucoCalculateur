package com.example.glucocalculateur.data.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.IOException

/** Dossier choisi par l'utilisateur dans le sélecteur d'Android ([treeUri]). */
class TreeBackupFolder(private val resolver: ContentResolver, private val treeUri: Uri) : BackupFolder {
    private val folderId = DocumentsContract.getTreeDocumentId(treeUri)

    /** Nom affiché du dossier, ou `null` s'il est inaccessible. */
    fun displayName(): String? = runCatching {
        val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, folderId)
        resolver.query(uri, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()

    override fun list(): List<FolderFile> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderId)
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME)
        val cursor = try {
            resolver.query(children, columns, null, null, null)
        } catch (e: RuntimeException) {
            // SecurityException, IllegalArgumentException… selon l'application qui fournit le dossier
            throw FolderUnavailableException(e)
        } ?: throw FolderUnavailableException()
        return cursor.use {
            buildList {
                while (it.moveToNext()) add(FolderFile(it.getString(0), it.getString(1).orEmpty()))
            }
        }
    }

    override fun create(name: String): FolderFile {
        val parent = DocumentsContract.buildDocumentUriUsingTree(treeUri, folderId)
        val uri = DocumentsContract.createDocument(resolver, parent, "application/json", name)
            ?: throw IOException("Création du fichier refusée")
        return FolderFile(DocumentsContract.getDocumentId(uri), name)
    }

    override fun write(file: FolderFile, content: ByteArray) {
        val stream = resolver.openOutputStream(uriOf(file), "w") ?: throw IOException("Flux d'écriture indisponible")
        stream.use { it.write(content) }
    }

    override fun read(file: FolderFile): ByteArray {
        val stream = resolver.openInputStream(uriOf(file)) ?: throw IOException("Flux de lecture indisponible")
        return stream.use { it.readBytes() }
    }

    override fun delete(file: FolderFile) {
        DocumentsContract.deleteDocument(resolver, uriOf(file))
    }

    fun uriOf(file: FolderFile): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, file.id)
}
