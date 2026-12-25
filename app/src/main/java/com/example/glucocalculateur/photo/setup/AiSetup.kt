package com.example.glucocalculateur.photo.setup

import android.os.Parcelable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.glucocalculateur.photo.AiConnection
import com.example.glucocalculateur.photo.AiConnectionStore
import com.example.glucocalculateur.photo.AiProvider
import com.example.glucocalculateur.photo.GeminiNano
import kotlinx.parcelize.Parcelize

/** Ce que l'utilisateur vient faire dans l'écran de connexion. */
enum class SetupGoal { CONNECT, PASTE_KEY, CHOOSE_MODEL, HELP }

private enum class Screen { WELCOME, PICKER, ADVANCED, ASSISTANT, CUSTOM, NANO, MANAGE }

@Parcelize
private data class Page(val screen: Screen, val provider: AiProvider? = null, val atKey: Boolean = false) : Parcelable

/** Parcours de connexion d'une IA : accueil, choix du service, assistant, puis gestion une fois connecté. */
@Composable
fun AiSetup(store: AiConnectionStore, goal: SetupGoal, onDone: () -> Unit) {
    val context = LocalContext.current
    // Ne démarre pas ML Kit : rien ne part vers Google avant l'avertissement.
    val nano = remember { GeminiNano.mayBeAvailable(context) }
    var page by rememberSaveable { mutableStateOf(firstPage(store, goal)) }

    fun open(provider: AiProvider) {
        val saved = store.find(provider)
        when {
            provider == AiProvider.CUSTOM -> page = Page(Screen.CUSTOM)
            provider == AiProvider.GEMINI_NANO -> page = Page(Screen.NANO)
            // Déjà connecté auparavant, ou sans clé : il suffit de l'activer.
            saved != null || !provider.needsKey -> {
                store.save(saved ?: AiConnection(provider, provider.baseUrl, apiKey = "", provider.defaultModel))
                store.progress = null
                onDone()
            }
            else -> page = Page(Screen.ASSISTANT, provider)
        }
    }

    val home = { if (store.active.value != null) page = Page(Screen.MANAGE) else onDone() }

    when (page.screen) {
        Screen.WELCOME -> WelcomeScreen(
            onTry = AiProvider.inGroup(AiProvider.Group.TRIAL).firstOrNull()?.let { trial -> { open(trial) } },
            onConnect = { page = Page(Screen.PICKER) },
            onDevice = { page = Page(Screen.NANO) }.takeIf { nano },
            onAdvanced = { page = Page(Screen.ADVANCED) },
            onSkip = onDone,
            onBack = home
        )
        Screen.PICKER -> ProviderPickerScreen(onPick = ::open, onBack = { page = Page(Screen.WELCOME) }, onClose = onDone)
        Screen.ADVANCED -> AdvancedScreen(onPick = ::open, onBack = { page = Page(Screen.WELCOME) }, onClose = onDone)
        Screen.ASSISTANT -> {
            val provider = checkNotNull(page.provider)
            KeyAssistantScreen(
                store = store,
                provider = provider,
                atKey = page.atKey,
                onBack = {
                    store.progress = null
                    page = when {
                        store.active.value?.provider == provider -> Page(Screen.MANAGE)
                        provider.group == AiProvider.Group.GUIDED -> Page(Screen.PICKER)
                        else -> Page(Screen.ADVANCED)
                    }
                },
                onClose = onDone
            )
        }
        Screen.CUSTOM -> CustomServiceScreen(
            store = store,
            onBack = {
                page = if (store.active.value?.provider == AiProvider.CUSTOM) Page(Screen.MANAGE) else Page(Screen.ADVANCED)
            },
            onDone = onDone
        )
        Screen.NANO -> NanoScreen(store = store, onBack = { page = Page(Screen.WELCOME) }, onDone = onDone)
        Screen.MANAGE -> ManageScreen(
            store = store,
            choosingModel = goal == SetupGoal.CHOOSE_MODEL,
            onChangeKey = { provider ->
                page = if (provider == AiProvider.CUSTOM) Page(Screen.CUSTOM) else Page(Screen.ASSISTANT, provider, atKey = true)
            },
            onHelp = { page = Page(Screen.ASSISTANT, it) },
            onChangeService = { page = Page(Screen.WELCOME) },
            onForgotten = { page = Page(Screen.WELCOME) },
            onDone = onDone
        )
    }
}

private fun firstPage(store: AiConnectionStore, goal: SetupGoal): Page {
    val active = store.active.value?.provider
    val guided = active != null && active.steps.isNotEmpty()
    return when {
        goal == SetupGoal.PASTE_KEY && active == AiProvider.CUSTOM -> Page(Screen.CUSTOM)
        goal == SetupGoal.PASTE_KEY && guided -> Page(Screen.ASSISTANT, active, atKey = true)
        goal == SetupGoal.HELP && guided -> Page(Screen.ASSISTANT, active)
        active != null -> Page(Screen.MANAGE)
        else -> store.progress?.let { Page(Screen.ASSISTANT, it.provider) } ?: Page(Screen.WELCOME)
    }
}
