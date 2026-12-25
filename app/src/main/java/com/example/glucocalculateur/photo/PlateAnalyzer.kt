package com.example.glucocalculateur.photo

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow

/** Réponse brute de l'IA, avec le nom du modèle et la durée, utiles pour juger l'essai. */
data class PlateAnalysis(val text: String, val model: String, val durationMillis: Long)

/** Analyse d'une photo de repas par l'IA que l'utilisateur a connectée. */
interface PlateAnalyzer {
    /** Nom de l'IA connectée, ou `null` s'il n'y en a pas. */
    val connectedTo: StateFlow<String?>

    /** @throws PlateAnalysisException si l'IA ne répond pas. */
    suspend fun analyze(photo: Bitmap): PlateAnalysis

    /** Écran de connexion, affiché par-dessus l'écran appelant. */
    @Composable
    fun ConnectionScreen(onDone: () -> Unit)
}

/** [message] : explication donnée par le service, si elle existe. */
class PlateAnalysisException(val reason: Reason, message: String? = null, cause: Throwable? = null) :
    Exception(message, cause) {
    enum class Reason { AUTH, MODEL_NOT_FOUND, QUOTA, BUSY, NETWORK, REJECTED, OTHER }
}
