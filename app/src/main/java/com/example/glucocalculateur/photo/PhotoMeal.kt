package com.example.glucocalculateur.photo

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** Analyse des photos de repas par l'IA que l'utilisateur a connectée. */
object PhotoMeal {
    private var instance: PlateAnalyzer? = null

    @Synchronized
    fun analyzer(context: Context): PlateAnalyzer =
        instance ?: ConnectedAnalyzer(AiConnectionStore(context.applicationContext)).also { instance = it }
}

private class ConnectedAnalyzer(private val store: AiConnectionStore) : PlateAnalyzer {
    override val connectedTo: StateFlow<ConnectedAi?> = store.active
        .map(::describe)
        .stateIn(CoroutineScope(SupervisorJob() + Dispatchers.Default), SharingStarted.Eagerly, describe(store.active.value))

    override suspend fun analyze(photo: Bitmap, prompt: String): String {
        val connection = store.active.value ?: throw PlateAnalysisException(PlateAnalysisException.Reason.AUTH)
        if (connection.provider == AiProvider.GEMINI_NANO) return GeminiNano.analyze(photo, prompt)
        return withContext(Dispatchers.IO) {
            // Réencodée depuis les pixels : ni lieu, ni date, ni modèle de téléphone ne partent avec la photo.
            val jpeg = ByteArrayOutputStream().also { photo.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
            AiClient(connection).describe(jpeg, prompt)
        }
    }

    private fun describe(connection: AiConnection?): ConnectedAi? =
        connection?.let { ConnectedAi(it.displayName, onDevice = it.provider == AiProvider.GEMINI_NANO) }

    @Composable
    override fun ConnectionScreen(onDone: () -> Unit) = AiConnectionScreen(store, onDone)
}
