package com.example.glucocalculateur.data.backup

import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** Fichier présent dans le dossier de sauvegarde ; [id] le désigne auprès du dossier. */
data class FolderFile(val id: String, val name: String)

/** Dossier où sont déposées les sauvegardes. */
interface BackupFolder {
    /** Fichiers du dossier ; lève [FolderUnavailableException] s'il n'est plus accessible. */
    fun list(): List<FolderFile>
    fun create(name: String): FolderFile
    fun write(file: FolderFile, content: ByteArray)
    fun read(file: FolderFile): ByteArray
    fun delete(file: FolderFile)
}

/** Le dossier a été supprimé ou déplacé, ou l'autorisation d'y accéder a été retirée. */
class FolderUnavailableException(cause: Throwable? = null) : IOException("Dossier de sauvegarde inaccessible", cause)

/**
 * Noms des sauvegardes automatiques : `gluco-auto-2026-12-25-143005.json`.
 *
 * Le préfixe diffère de celui de l'export manuel (`gluco-backup-…`), pour que la rotation
 * ne supprime jamais un fichier exporté par l'utilisateur dans le même dossier.
 */
object BackupFileNames {
    private val PATTERN = Regex("""gluco-auto-(\d{4}-\d{2}-\d{2}-\d{6})\.json""")
    private val STAMP = DateTimeFormatter.ofPattern("uuuu-MM-dd-HHmmss")

    fun nameFor(time: LocalDateTime): String = "gluco-auto-${time.format(STAMP)}.json"

    /** Date de la sauvegarde, ou `null` si le fichier n'est pas une sauvegarde automatique. */
    fun timeOf(name: String): LocalDateTime? {
        val stamp = PATTERN.matchEntire(name)?.groupValues?.get(1) ?: return null
        return try {
            LocalDateTime.parse(stamp, STAMP)
        } catch (_: DateTimeParseException) {
            null
        }
    }
}

/** Dernière sauvegarde écrite : sert à ne pas en refaire une si rien n'a changé. */
data class WrittenBackup(val fileName: String, val contentHash: String)

/** Écrit les sauvegardes dans un [BackupFolder] et ne garde que les plus récentes. */
class BackupWriter(private val folder: BackupFolder, private val keep: Int = KEPT_BACKUPS) {

    /**
     * Sauvegarde [content], sauf si [previous] contient déjà la même chose et se trouve encore dans le dossier.
     *
     * Un fichier existant n'est jamais réécrit, et les anciens ne sont supprimés qu'après relecture du nouveau.
     */
    fun write(content: String, now: LocalDateTime, previous: WrittenBackup?): WrittenBackup {
        val bytes = content.toByteArray(Charsets.UTF_8)
        val hash = sha256(bytes)
        val existing = folder.list()
        if (previous != null && previous.contentHash == hash && existing.any { it.name == previous.fileName }) {
            return previous
        }

        val file = folder.create(BackupFileNames.nameFor(now))
        try {
            folder.write(file, bytes)
            if (!folder.read(file).contentEquals(bytes)) throw IOException("Sauvegarde relue différente")
        } catch (e: Exception) {
            runCatching { folder.delete(file) }
            throw e
        }

        // Le nouveau fichier est compté à part : il est conservé même si l'horloge du téléphone a reculé.
        existing.filter { BackupFileNames.timeOf(it.name) != null }
            .sortedByDescending { it.name }
            .drop(keep - 1)
            .forEach { runCatching { folder.delete(it) } }
        return WrittenBackup(file.name, hash)
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    companion object {
        const val KEPT_BACKUPS = 10
    }
}
