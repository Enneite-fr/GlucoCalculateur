package com.example.glucocalculateur.photo

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import androidx.compose.runtime.Composable
import com.example.glucocalculateur.photo.PlateAnalysisException.Reason
import com.example.glucocalculateur.photo.setup.AiSetup
import com.example.glucocalculateur.photo.setup.SetupGoal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Analyse des photos de repas par l'IA que l'utilisateur a connectée. */
object PhotoMeal {
    private var instance: PlateAnalyzer? = null

    @Synchronized
    fun analyzer(context: Context): PlateAnalyzer = instance ?: context.applicationContext
        .let { ConnectedAnalyzer(it, AiConnectionStore(it)) }
        .also { instance = it }
}

internal class ConnectedAnalyzer(private val context: Context, private val store: AiConnectionStore) : PlateAnalyzer {
    override val connectedTo: StateFlow<ConnectedAi?> = combine(store.active, store.consents) { active, _ -> describe(active) }
        .stateIn(CoroutineScope(SupervisorJob() + Dispatchers.Default), SharingStarted.Eagerly, describe(store.active.value))

    override fun giveConsent() {
        store.active.value?.let(store::giveConsent)
    }

    override suspend fun analyze(photo: Bitmap, prompt: String): String {
        val connection = store.active.value ?: throw PlateAnalysisException(Reason.INVALID_KEY)
        // Dernier contrôle avant tout envoi, quel que soit l'écran appelant.
        if (!store.hasConsent(connection)) throw PlateAnalysisException(Reason.NO_CONSENT)
        if (connection.provider == AiProvider.GEMINI_NANO) return GeminiNano.analyze(context, photo, prompt)
        // Réencodée depuis les pixels : ni lieu, ni date, ni modèle de téléphone ne partent avec la photo.
        val jpeg = withContext(Dispatchers.Default) {
            ByteArrayOutputStream().also { photo.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
        }
        return retryWhenOverloaded { callService(context) { AiClient(connection).describe(jpeg, prompt) } }
    }

    private fun describe(connection: AiConnection?): ConnectedAi? =
        connection?.let { ConnectedAi(it.provider, it.displayName, store.hasConsent(it)) }

    @Composable
    override fun ConnectionScreen(goal: SetupGoal, onDone: (connected: Boolean) -> Unit) =
        AiSetup(store, goal, onDone = { onDone(store.active.value != null) })
}

/** Nouvel essai après une courte attente : une surcharge du service ne dure souvent que quelques secondes. */
internal suspend fun <T> retryWhenOverloaded(waitsMillis: List<Long> = listOf(2_000, 6_000), block: suspend () -> T): T {
    for (wait in waitsMillis) {
        try {
            return block()
        } catch (e: PlateAnalysisException) {
            if (e.reason != Reason.SERVICE_DOWN) throw e
            delay(wait)
        }
    }
    return block()
}

/** Exécute un appel réseau hors du fil principal, en distinguant un téléphone hors ligne d'un service muet. */
internal suspend fun <T> callService(context: Context, block: () -> T): T = withContext(Dispatchers.IO) {
    try {
        block()
    } catch (e: PlateAnalysisException) {
        val offline = context.getSystemService(ConnectivityManager::class.java)?.activeNetwork == null
        if (e.reason == Reason.NETWORK && offline) throw PlateAnalysisException(Reason.OFFLINE, e.message, e)
        throw e
    }
}
