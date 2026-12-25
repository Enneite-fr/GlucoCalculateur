package com.example.glucocalculateur.photo

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow

/** Réponse brute de l'IA, avec le nom du modèle et la durée, utiles pour juger l'essai. */
data class PlateAnalysis(val text: String, val model: String, val durationMillis: Long)

/** Analyse d'une photo de repas par une IA qui s'exécute sur le téléphone. */
interface PlateAnalyzer {
    enum class Status { UNAVAILABLE, DOWNLOADABLE, READY }

    suspend fun status(): Status

    /** Télécharge le modèle ; émet la part reçue (0 à 1), ou `null` si elle est inconnue. */
    fun download(): Flow<Float?>

    /** @throws PlateAnalysisException si l'IA ne répond pas. */
    suspend fun analyze(photo: Bitmap): PlateAnalysis
}

class PlateAnalysisException(val reason: Reason, cause: Throwable) : Exception(cause.message, cause) {
    enum class Reason { BUSY, QUOTA, STORAGE, UPDATE_NEEDED, OTHER }
}
