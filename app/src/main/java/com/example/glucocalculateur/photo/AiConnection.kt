package com.example.glucocalculateur.photo

import java.net.URI
import java.net.URISyntaxException

data class AiConnection(val provider: AiProvider, val baseUrl: String, val apiKey: String, val model: String) {
    /** Nom du service ou, pour une adresse personnelle, du serveur. */
    val displayName: String get() = provider.label ?: URI(baseUrl).host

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
