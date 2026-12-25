package com.example.glucocalculateur.photo

import android.graphics.Bitmap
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

/** Variante d'essai : analyse par Gemini Nano, le modèle intégré au téléphone. */
object PhotoMeal {
    val analyzer: PlateAnalyzer? = GeminiNanoAnalyzer()
}

private class GeminiNanoAnalyzer : PlateAnalyzer {
    private val model by lazy { Generation.getClient() }

    override suspend fun status(): PlateAnalyzer.Status = translatingErrors {
        when (model.checkStatus()) {
            FeatureStatus.AVAILABLE -> PlateAnalyzer.Status.READY
            FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> PlateAnalyzer.Status.DOWNLOADABLE
            else -> PlateAnalyzer.Status.UNAVAILABLE
        }
    }

    override fun download(): Flow<Float?> = flow {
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

    override suspend fun analyze(photo: Bitmap): PlateAnalysis = translatingErrors {
        val start = System.nanoTime()
        val response = model.generateContent(
            generateContentRequest(ImagePart(photo), TextPart(PlateAnswer.PROMPT)) {
                temperature = 0.2f
                seed = 1
            }
        )
        val duration = (System.nanoTime() - start) / 1_000_000
        PlateAnalysis(
            text = response.candidates.firstOrNull()?.text.orEmpty(),
            model = try {
                model.getBaseModelName()
            } catch (e: GenAiException) {
                "Gemini Nano"
            },
            durationMillis = duration
        )
    }

    private inline fun <T> translatingErrors(block: () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: GenAiException) {
        throw PlateAnalysisException(
            when (e.errorCode) {
                GenAiException.ErrorCode.BUSY -> PlateAnalysisException.Reason.BUSY
                GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED -> PlateAnalysisException.Reason.QUOTA
                GenAiException.ErrorCode.NOT_ENOUGH_DISK_SPACE -> PlateAnalysisException.Reason.STORAGE
                GenAiException.ErrorCode.NEEDS_SYSTEM_UPDATE,
                GenAiException.ErrorCode.AICORE_INCOMPATIBLE -> PlateAnalysisException.Reason.UPDATE_NEEDED
                else -> PlateAnalysisException.Reason.OTHER
            },
            e
        )
    }
}
