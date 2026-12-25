package com.example.glucocalculateur.photo

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow

/** IA connectée. Avec [onDevice], la photo ne quitte pas le téléphone. */
data class ConnectedAi(val name: String, val onDevice: Boolean)

/** Analyse d'une photo de repas par l'IA que l'utilisateur a connectée. */
interface PlateAnalyzer {
    /** IA connectée, ou `null` s'il n'y en a pas. */
    val connectedTo: StateFlow<ConnectedAi?>

    /**
     * Réponse de l'IA à [prompt] (voir [PlateAnswer]).
     * @throws PlateAnalysisException si l'IA ne répond pas.
     */
    suspend fun analyze(photo: Bitmap, prompt: String): String

    /** Écran de connexion, affiché par-dessus l'écran appelant. */
    @Composable
    fun ConnectionScreen(onDone: () -> Unit)
}

/** [message] : explication donnée par le service, si elle existe. */
class PlateAnalysisException(val reason: Reason, message: String? = null, cause: Throwable? = null) :
    Exception(message, cause) {
    enum class Reason { AUTH, MODEL_NOT_FOUND, QUOTA, BUSY, NETWORK, REJECTED, STORAGE, UPDATE_NEEDED, OTHER }
}
