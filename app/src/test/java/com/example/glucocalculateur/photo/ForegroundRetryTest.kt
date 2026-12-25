package com.example.glucocalculateur.photo

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.example.glucocalculateur.photo.PlateAnalysisException.Reason
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class ForegroundRetryTest {
    private val owner = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }
    private var calls = 0

    @Test
    fun waitsForReturnToScreenThenStartsAgain() = runBlocking {
        var answer: String? = null
        val job = launch {
            answer = retryAfterBackground(owner.lifecycle, settleMillis = 0) {
                if (++calls > 1) return@retryAfterBackground "riz"
                owner.lifecycle.currentState = Lifecycle.State.CREATED
                throw PlateAnalysisException(Reason.OFFLINE)
            }
        }
        repeat(5) { yield() }
        assertEquals("Rien n'est relancé tant que l'application est en arrière-plan", 1, calls)
        owner.lifecycle.currentState = Lifecycle.State.RESUMED
        job.join()
        assertEquals("riz", answer)
        assertEquals(2, calls)
    }

    @Test
    fun otherFailuresAreShownAtOnce() = runBlocking {
        suspend fun reason(reason: Reason, leaves: Boolean): Reason? {
            calls = 0
            return try {
                retryAfterBackground(owner.lifecycle, settleMillis = 0) {
                    calls++
                    if (leaves) {
                        owner.lifecycle.currentState = Lifecycle.State.CREATED
                        owner.lifecycle.currentState = Lifecycle.State.RESUMED
                    }
                    throw PlateAnalysisException(reason)
                }
            } catch (e: PlateAnalysisException) {
                e.reason
            }
        }
        assertEquals(Reason.OFFLINE, reason(Reason.OFFLINE, leaves = false))
        assertEquals(1, calls)
        assertEquals(Reason.INVALID_KEY, reason(Reason.INVALID_KEY, leaves = true))
        assertEquals(1, calls)
        // Le nombre de relances reste limité.
        assertEquals(Reason.NETWORK, reason(Reason.NETWORK, leaves = true))
        assertEquals(3, calls)
    }
}
