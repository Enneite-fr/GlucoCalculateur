package com.example.glucocalculateur.photo

import java.net.URI
import java.net.URISyntaxException

/** Services proposés. Tous acceptent le format « chat completions » d'OpenAI, sauf Claude (voir [AiClient]). */
enum class AiProvider(val label: String?, val baseUrl: String, val defaultModel: String, val keyUrl: String?) {
    GEMINI(
        "Google Gemini", "https://generativelanguage.googleapis.com/v1beta/openai",
        "gemini-3.1-flash-lite", "https://aistudio.google.com/apikey"
    ),
    OPENAI("OpenAI", "https://api.openai.com/v1", "gpt-5.4-mini", "https://platform.openai.com/api-keys"),
    MISTRAL("Mistral", "https://api.mistral.ai/v1", "mistral-large-4-0", "https://console.mistral.ai/api-keys"),

    CLAUDE("Claude", "https://api.anthropic.com/v1", "claude-opus-5-6", "https://platform.claude.com/settings/keys"),

    /** Adresse saisie par l'utilisateur : IA autohébergée ou autre service compatible. */
    CUSTOM(null, "", "", null)
}

data class AiConnection(val provider: AiProvider, val baseUrl: String, val apiKey: String, val model: String) {
    val displayName: String get() = "${provider.label ?: URI(baseUrl).host} ($model)"

    /** La clé ne doit pas apparaître dans un message d'erreur ou un journal. */
    override fun toString() = "AiConnection($provider, $model)"
}

/** Contrôle de l'adresse d'une IA personnelle. */
object AiAddress {
    sealed interface Result {
        data class Valid(val baseUrl: String) : Result
        data object Invalid : Result

        /** http vers Internet : la clé et la photo circuleraient en clair. */
        data object Insecure : Result
    }

    private val localSuffixes = listOf(".local", ".lan", ".home", ".internal", ".home.arpa")
    private val ipv4 = Regex("(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})")

    fun check(raw: String): Result {
        val uri = try {
            URI(raw.trim().trimEnd('/').removeSuffix("/chat/completions"))
        } catch (e: URISyntaxException) {
            return Result.Invalid
        }
        val host = uri.host ?: return Result.Invalid
        val scheme = uri.scheme?.lowercase()
        if (scheme !in setOf("http", "https") || uri.userInfo != null || uri.query != null || uri.fragment != null) {
            return Result.Invalid
        }
        if (scheme == "http" && !isLocal(host)) return Result.Insecure
        val url = uri.toString()
        return Result.Valid(if (uri.path.isNullOrEmpty()) "$url/v1" else url)
    }

    private fun isLocal(host: String): Boolean {
        val name = host.lowercase()
        ipv4.matchEntire(name)?.let { match ->
            val (a, b) = match.destructured.toList().map { it.toInt() }
            return a == 10 || a == 127 || (a == 192 && b == 168) || (a == 172 && b in 16..31) ||
                (a == 169 && b == 254) || (a == 100 && b in 64..127)
        }
        if (name.startsWith("[")) {
            return name == "[::1]" || name.startsWith("[fc") || name.startsWith("[fd") || name.startsWith("[fe80")
        }
        return '.' !in name || localSuffixes.any(name::endsWith)
    }
}
