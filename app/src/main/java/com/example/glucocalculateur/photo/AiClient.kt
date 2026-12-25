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
import kotlin.math.ceil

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

    /** Vérifie la clé et le modèle par une courte question, sans aucune donnée de l'utilisateur. */
    fun test() {
        val message = JSONObject().put("role", "user").put("content", "Réponds seulement : OK")
        val body = JSONObject().put("model", connection.model).put("messages", JSONArray().put(message))
        if (isClaude) body.put("max_tokens", 1_000)
        limitReasoning(body)
        request(if (isClaude) "messages" else "chat/completions", body)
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
        limitReasoning(body)

        val response = request("chat/completions", body)
        val message = (response as? JSONObject)?.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
        return message?.let(::textOf).orEmpty()
    }

    /** Certains modèles Gemini 4 réfléchissent très longtemps par défaut, au point de dépasser le délai de réponse. */
    private fun limitReasoning(body: JSONObject) {
        val slow = connection.model.startsWith("gemini-4") || connection.model.startsWith("gemini-helium")
        if (connection.provider == AiProvider.GEMINI && slow) body.put("reasoning_effort", "low")
    }

    /** Modèles proposés par le service, par ordre alphabétique, sans ceux qu'il signale incapables de lire une image. */
    fun listModels(): List<String> {
        val models = fetchModels()
        return idsOf(models.filter { readsImages(it) != false }.ifEmpty { models })
    }

    /** Premier modèle que le service déclare capable de lire une image, ou `null` s'il n'en signale aucun. */
    fun suggestModel(): String? = idsOf(fetchModels().filter { readsImages(it) == true }).firstOrNull()

    private fun fetchModels(): List<JSONObject> {
        val response = request(if (isClaude) "models?limit=1000" else "models", null) as? JSONObject
        val data = response?.optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull(data::optJSONObject)
    }

    private fun idsOf(models: List<JSONObject>): List<String> = models
        .mapNotNull { it.optString("id").removePrefix("models/").takeIf(String::isNotEmpty) }
        .distinct()
        .sorted()

    /** Chaque service décrit les capacités à sa façon ; `null` s'il ne dit rien. */
    private fun readsImages(model: JSONObject): Boolean? = when (val capabilities = model.opt("capabilities")) {
        is JSONArray -> (0 until capabilities.length()).any { capabilities.optString(it) == "vision" }
        is JSONObject -> (capabilities.optJSONObject("image_input")?.opt("supported") ?: capabilities.opt("vision")) as? Boolean
        else -> null
    }

    private fun textOf(message: JSONObject): String = when (val content = message.opt("content")) {
        is String -> content
        is JSONArray -> joinText(content)
        else -> ""
    }

    private fun joinText(parts: JSONArray): String =
        (0 until parts.length()).joinToString("") { parts.optJSONObject(it)?.optString("text").orEmpty() }

    private fun request(path: String, body: JSONObject?): Any? {
        val start = System.nanoTime()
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
                val reason = when {
                    // Gemini répond 400, et non 401, quand la clé est mauvaise.
                    status == 400 && detail?.contains("API key", ignoreCase = true) == true -> Reason.INVALID_KEY
                    // OpenAI répond 429, et non 402, quand le compte n'a plus de crédit.
                    status == 429 && errorCode(json) == "insufficient_quota" -> Reason.PAYMENT
                    else -> reasonFor(status)
                }
                val wait = if (reason == Reason.RATE_LIMIT) retryAfterSeconds(http.getHeaderField("Retry-After")) else null
                throw PlateAnalysisException(reason, detail, retryAfterSeconds = wait)
            }
            return json
        } catch (e: IOException) {
            // Type d'erreur et durée seulement : ils suffisent à distinguer un délai dépassé d'une connexion coupée.
            val seconds = (System.nanoTime() - start) / 1_000_000_000
            throw PlateAnalysisException(Reason.NETWORK, "${e.javaClass.simpleName}, $seconds s", e)
        } finally {
            http.disconnect()
        }
    }

    private fun reasonFor(status: Int): Reason = when (status) {
        401 -> Reason.INVALID_KEY
        402 -> Reason.PAYMENT
        403 -> Reason.FORBIDDEN
        404 -> Reason.MODEL_NOT_FOUND
        429 -> Reason.RATE_LIMIT
        in 500..599 -> Reason.SERVICE_DOWN
        in 400..499 -> Reason.REJECTED
        else -> Reason.OTHER
    }

    /** Attente demandée par le service ; une minute s'il ne la précise pas, car les limites sont comptées par minute. */
    private fun retryAfterSeconds(header: String?): Int =
        header?.trim()?.toDoubleOrNull()?.let { ceil(it).toInt() }?.coerceIn(1, 3_600) ?: 60

    private fun errorOf(json: Any?): Any? = (if (json is JSONArray) json.optJSONObject(0) else json as? JSONObject)?.opt("error")

    private fun errorCode(json: Any?): String? = (errorOf(json) as? JSONObject)?.optString("code")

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
