package com.example.glucocalculateur.photo

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import com.example.glucocalculateur.photo.setup.SetupGoal
import kotlinx.coroutines.flow.StateFlow

/** IA connectée. [hasConsent] : l'utilisateur a accepté de lui envoyer ses photos. */
data class ConnectedAi(val provider: AiProvider, val name: String, val hasConsent: Boolean) {
    /** La photo ne quitte pas le téléphone. */
    val onDevice: Boolean get() = provider == AiProvider.GEMINI_NANO
}

/** Analyse d'une photo de repas par l'IA que l'utilisateur a connectée. */
interface PlateAnalyzer {
    /** IA connectée, ou `null` s'il n'y en a pas. */
    val connectedTo: StateFlow<ConnectedAi?>

    /** Enregistre l'accord de l'utilisateur pour l'IA connectée. */
    fun giveConsent()

    /**
     * Réponse de l'IA à [prompt] (voir [PlateAnswer]). Rien n'est envoyé sans accord.
     * @throws PlateAnalysisException si l'IA ne répond pas.
     */
    suspend fun analyze(photo: Bitmap, prompt: String): String

    /** Écran de connexion, affiché par-dessus l'écran appelant. [onDone] indique si une IA est connectée. */
    @Composable
    fun ConnectionScreen(goal: SetupGoal, onDone: (connected: Boolean) -> Unit)
}

/**
 * [message] : explication donnée par le service, si elle existe.
 * [retryAfterSeconds] : attente avant de réessayer, si le service limite les demandes.
 */
class PlateAnalysisException(
    val reason: Reason,
    message: String? = null,
    cause: Throwable? = null,
    val retryAfterSeconds: Int? = null
) : Exception(message, cause) {
    enum class Reason {
        INVALID_KEY, PAYMENT, FORBIDDEN, MODEL_NOT_FOUND, RATE_LIMIT, SERVICE_DOWN, OFFLINE, NETWORK, REJECTED,
        BUSY, STORAGE, UPDATE_NEEDED, NO_CONSENT, OTHER
    }
}
