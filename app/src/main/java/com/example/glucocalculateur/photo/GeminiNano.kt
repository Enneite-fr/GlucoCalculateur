package com.example.glucocalculateur.photo

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import com.example.glucocalculateur.photo.PlateAnalysisException.Reason
import com.google.mlkit.common.MlKit
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Gemini Nano, le modèle intégré à certains téléphones. La photo est analysée sur place.
 *
 * ML Kit, la bibliothèque de Google utilisée ici, envoie à Google des mesures techniques. Son démarrage automatique est
 * donc retiré du manifeste, et chaque fonction ci-dessous ne doit être appelée qu'une fois l'avertissement accepté.
 * Seule [mayBeAvailable] peut l'être avant : elle ne fait pas appel à ML Kit.
 */
object GeminiNano {
    enum class Status { READY, DOWNLOADABLE, UNAVAILABLE }

    private var client: GenerativeModel? = null

    /** Le service d'IA d'Android est installé ; le téléphone peut malgré tout être incompatible. */
    fun mayBeAvailable(context: Context): Boolean = try {
        context.packageManager.getPackageInfo("com.google.android.aicore", 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    /** Démarre ML Kit au premier appel. */
    @Synchronized
    private fun model(context: Context): GenerativeModel = client ?: run {
        MlKit.initialize(context.applicationContext)
        Generation.getClient().also { client = it }
    }

    suspend fun status(context: Context): Status = try {
        when (model(context).checkStatus()) {
            FeatureStatus.AVAILABLE -> Status.READY
            FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> Status.DOWNLOADABLE
            else -> Status.UNAVAILABLE
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Selon le téléphone, l'absence du service système se signale par différentes erreurs.
        Status.UNAVAILABLE
    }

    /** Télécharge le modèle. Émet l'avancement de 0 à 1, ou `null` s'il est inconnu. */
    fun download(context: Context): Flow<Float?> = flow {
        translatingErrors {
            var total = 0L
            model(context).download().collect { status ->
                when (status) {
                    is DownloadStatus.DownloadStarted -> {
                        total = status.bytesToDownload
                        emit(null)
                    }
                    is DownloadStatus.DownloadProgress ->
                        emit(if (total > 0) (status.totalBytesDownloaded.toFloat() / total).coerceIn(0f, 1f) else null)
                    is DownloadStatus.DownloadFailed -> throw status.e
                    else -> Unit
                }
            }
        }
    }

    suspend fun analyze(context: Context, photo: Bitmap, prompt: String): String = translatingErrors {
        model(context).generateContent(
            generateContentRequest(ImagePart(photo), TextPart(prompt)) {
                temperature = 0.2f
            }
        ).candidates.firstOrNull()?.text.orEmpty()
    }

    private inline fun <T> translatingErrors(block: () -> T): T = try {
        block()
    } catch (e: GenAiException) {
        throw PlateAnalysisException(
            when (e.errorCode) {
                GenAiException.ErrorCode.BUSY -> Reason.BUSY
                GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED -> Reason.RATE_LIMIT
                GenAiException.ErrorCode.NOT_ENOUGH_DISK_SPACE -> Reason.STORAGE
                GenAiException.ErrorCode.NEEDS_SYSTEM_UPDATE,
                GenAiException.ErrorCode.AICORE_INCOMPATIBLE -> Reason.UPDATE_NEEDED
                else -> Reason.OTHER
            },
            cause = e
        )
    }
}
