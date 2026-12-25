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

/** Variante d'essai : analyse par l'IA que l'utilisateur a connectée. */
object PhotoMeal {
    private var instance: PlateAnalyzer? = null

    @Synchronized
    fun analyzer(context: Context): PlateAnalyzer? =
        instance ?: ConnectedAnalyzer(AiConnectionStore(context.applicationContext)).also { instance = it }
}

private class ConnectedAnalyzer(private val store: AiConnectionStore) : PlateAnalyzer {
    override val connectedTo: StateFlow<String?> = store.active
        .map { it?.displayName }
        .stateIn(CoroutineScope(SupervisorJob() + Dispatchers.Default), SharingStarted.Eagerly, store.active.value?.displayName)

    override suspend fun analyze(photo: Bitmap): PlateAnalysis {
        val connection = store.active.value ?: throw PlateAnalysisException(PlateAnalysisException.Reason.AUTH)
        return withContext(Dispatchers.IO) {
            // Réencodée depuis les pixels : ni lieu, ni date, ni modèle de téléphone ne partent avec la photo.
            val jpeg = ByteArrayOutputStream().also { photo.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
            val start = System.nanoTime()
            val text = AiClient(connection).describe(jpeg, PlateAnswer.PROMPT)
            PlateAnalysis(text, connection.displayName, (System.nanoTime() - start) / 1_000_000)
        }
    }

    @Composable
    override fun ConnectionScreen(onDone: () -> Unit) = AiConnectionScreen(store, onDone)
}
