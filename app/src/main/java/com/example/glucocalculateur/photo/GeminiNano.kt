package com.example.glucocalculateur.photo

import android.graphics.Bitmap
import com.example.glucocalculateur.photo.PlateAnalysisException.Reason
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Gemini Nano, le modèle intégré à certains téléphones. La photo est analysée sur place. */
object GeminiNano {
    enum class Status { READY, DOWNLOADABLE, UNAVAILABLE }

    private val model by lazy { Generation.getClient() }

    suspend fun status(): Status = try {
        when (model.checkStatus()) {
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
    fun download(): Flow<Float?> = flow {
        translatingErrors {
            var total = 0L
            model.download().collect { status ->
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

    suspend fun analyze(photo: Bitmap, prompt: String): String = translatingErrors {
        model.generateContent(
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
                GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED -> Reason.QUOTA
                GenAiException.ErrorCode.NOT_ENOUGH_DISK_SPACE -> Reason.STORAGE
                GenAiException.ErrorCode.NEEDS_SYSTEM_UPDATE,
                GenAiException.ErrorCode.AICORE_INCOMPATIBLE -> Reason.UPDATE_NEEDED
                else -> Reason.OTHER
            },
            cause = e
        )
    }
}
