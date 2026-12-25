package com.example.glucocalculateur.photo

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.glucocalculateur.photo.PlateAnalysisException.Reason
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * Exécute [block] et le relance si l'application a quitté l'écran entre-temps : depuis Android 15, le système coupe
 * le réseau d'une application en arrière-plan au bout de quelques secondes. La relance attend le retour à l'écran.
 */
internal suspend fun <T> retryAfterBackground(
    lifecycle: Lifecycle,
    maxRetries: Int = 2,
    settleMillis: Long = 1_000,
    block: suspend () -> T
): T {
    var leftScreen = false
    val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) leftScreen = true }
    lifecycle.addObserver(observer)
    try {
        repeat(maxRetries) {
            leftScreen = false
            try {
                return block()
            } catch (e: PlateAnalysisException) {
                if (!leftScreen || (e.reason != Reason.NETWORK && e.reason != Reason.OFFLINE)) throw e
            }
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.STARTED) }
            // Laisse à Android le temps de rétablir le réseau.
            delay(settleMillis)
        }
        return block()
    } finally {
        lifecycle.removeObserver(observer)
    }
}
