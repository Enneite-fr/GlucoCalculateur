package com.example.glucocalculateur.photo

import com.example.glucocalculateur.photo.PlateAnalysisException.Reason
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/**
 * Appels au service choisi : API Messages pour Claude, « chat completions » pour les autres.
 * Bloquant : à utiliser hors du fil principal.
 */
class AiClient(private val connection: AiConnection, private val readTimeoutMillis: Int = 180_000) {
    private val isClaude = connection.provider == AiProvider.CLAUDE

    /** Réponse de l'IA à [prompt] pour la photo [jpeg]. */
    fun describe(jpeg: ByteArray, prompt: String): String {
        val photo = Base64.getEncoder().encodeToString(jpeg)
        val answer = if (isClaude) askClaude(photo, prompt) else askChatCompletions(photo, prompt)
        // Certains modèles ouverts écrivent leur réflexion avant la réponse.
        return answer.substringAfterLast("</think>").takeIf { it.isNotBlank() } ?: throw PlateAnalysisException(Reason.OTHER)
    }

    private fun askClaude(photo: String, prompt: String): String {
        val source = JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", photo)
        val content = JSONArray()
            .put(JSONObject().put("type", "image").put("source", source))
            .put(JSONObject().put("type", "text").put("text", prompt))
        val body = JSONObject()
            .put("model", connection.model)
            // Obligatoire ; comprend la réflexion du modèle, d'où la marge.
            .put("max_tokens", 16_000)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))

        val response = request("messages", body) as? JSONObject
        if (response?.optString("stop_reason") == "refusal") {
            val details = response.optJSONObject("stop_details")
            throw PlateAnalysisException(Reason.REJECTED, details?.takeUnless { it.isNull("explanation") }?.optString("explanation"))
        }
        return response?.optJSONArray("content")?.let(::joinText).orEmpty()
    }

    private fun askChatCompletions(photo: String, prompt: String): String {
        val dataUrl = "data:image/jpeg;base64,$photo"
        val image = JSONObject().put("type", "image_url")
            // Mistral documente une simple chaîne, les autres un objet.
            .put("image_url", if (connection.provider == AiProvider.MISTRAL) dataUrl else JSONObject().put("url", dataUrl))
        val content = JSONArray().put(JSONObject().put("type", "text").put("text", prompt)).put(image)
        // Ni température ni longueur maximale : certains modèles refusent ces réglages.
        val body = JSONObject()
            .put("model", connection.model)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))

        val response = request("chat/completions", body)
        val message = (response as? JSONObject)?.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
        return message?.let(::textOf).orEmpty()
    }

    /** Modèles proposés par le service, par ordre alphabétique, sans ceux qu'il signale incapables de lire une image. */
    fun listModels(): List<String> {
        val data = (request(if (isClaude) "models?limit=1000" else "models", null) as? JSONObject)?.optJSONArray("data") ?: return emptyList()
        val models = (0 until data.length()).mapNotNull(data::optJSONObject)
        return models.filter(::mayReadImages).ifEmpty { models }
            .mapNotNull { it.optString("id").removePrefix("models/").takeIf(String::isNotEmpty) }
            .distinct()
            .sorted()
    }

    /** Chaque service décrit les capacités à sa façon, ou pas du tout : dans le doute, le modèle est proposé. */
    private fun mayReadImages(model: JSONObject): Boolean = when (val capabilities = model.opt("capabilities")) {
        is JSONArray -> (0 until capabilities.length()).any { capabilities.optString(it) == "vision" }
        is JSONObject -> capabilities.optJSONObject("image_input")?.optBoolean("supported", true)
            ?: capabilities.optBoolean("vision", true)
        else -> true
    }

    private fun textOf(message: JSONObject): String = when (val content = message.opt("content")) {
        is String -> content
        is JSONArray -> joinText(content)
        else -> ""
    }

    private fun joinText(parts: JSONArray): String =
        (0 until parts.length()).joinToString("") { parts.optJSONObject(it)?.optString("text").orEmpty() }

    private fun request(path: String, body: JSONObject?): Any? {
        val http = URL("${connection.baseUrl}/$path").openConnection() as HttpURLConnection
        try {
            // Une redirection pourrait envoyer la clé à un autre serveur.
            http.instanceFollowRedirects = false
            http.connectTimeout = 15_000
            http.readTimeout = readTimeoutMillis
            http.setRequestProperty("Accept", "application/json")
            if (isClaude) {
                http.setRequestProperty("x-api-key", connection.apiKey)
                http.setRequestProperty("anthropic-version", CLAUDE_API_VERSION)
            } else if (connection.apiKey.isNotEmpty()) {
                http.setRequestProperty("Authorization", "Bearer ${connection.apiKey}")
            }
            if (body != null) {
                val bytes = body.toString().toByteArray()
                http.doOutput = true
                http.setRequestProperty("Content-Type", "application/json")
                http.setFixedLengthStreamingMode(bytes.size)
                http.outputStream.use { it.write(bytes) }
            }
            val status = http.responseCode
            val text = (if (status < 400) http.inputStream else http.errorStream)
                ?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            val json = try {
                JSONTokener(text).nextValue()
            } catch (e: JSONException) {
                null
            }
            if (status !in 200..299) {
                val detail = errorDetail(json)
                // Gemini répond 400, et non 401, quand la clé est mauvaise.
                val badKey = status == 400 && detail?.contains("API key", ignoreCase = true) == true
                throw PlateAnalysisException(if (badKey) Reason.AUTH else reasonFor(status), detail)
            }
            return json
        } catch (e: IOException) {
            throw PlateAnalysisException(Reason.NETWORK, cause = e)
        } finally {
            http.disconnect()
        }
    }

    private fun reasonFor(status: Int): Reason = when (status) {
        401, 403 -> Reason.AUTH
        404 -> Reason.MODEL_NOT_FOUND
        402, 429 -> Reason.QUOTA
        in 500..599 -> Reason.BUSY
        in 400..499 -> Reason.REJECTED
        else -> Reason.OTHER
    }

    /** Explication du service, quel que soit son format ; la clé en est retirée si elle y figure. */
    private fun errorDetail(json: Any?): String? {
        val root = if (json is JSONArray) json.optJSONObject(0) else json as? JSONObject
        val error = root?.opt("error")
        val message = when (error) {
            is JSONObject -> error.optString("message").ifEmpty { error.optString("description") }
            is String -> error
            else -> root?.optString("message")
        }
        return message?.takeIf { it.isNotBlank() }
            ?.let { if (connection.apiKey.isEmpty()) it else it.replace(connection.apiKey, "•••") }
            ?.take(300)
    }

    private companion object {
        const val CLAUDE_API_VERSION = "2026-10-21"
    }
}
