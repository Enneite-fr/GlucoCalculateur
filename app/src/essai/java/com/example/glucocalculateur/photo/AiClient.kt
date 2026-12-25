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

/** Appels à l'API « chat completions » du service choisi. Bloquant : à utiliser hors du fil principal. */
class AiClient(private val connection: AiConnection, private val readTimeoutMillis: Int = 180_000) {

    /** Réponse de l'IA à [prompt] pour la photo [jpeg]. */
    fun describe(jpeg: ByteArray, prompt: String): String {
        val dataUrl = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg)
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
        return message?.let(::textOf)?.takeIf { it.isNotBlank() } ?: throw PlateAnalysisException(Reason.OTHER)
    }

    /** Modèles proposés par le service, par ordre alphabétique. */
    fun listModels(): List<String> {
        val data = (request("models", null) as? JSONObject)?.optJSONArray("data") ?: return emptyList()
        return (0 until data.length())
            .mapNotNull { data.optJSONObject(it)?.optString("id")?.removePrefix("models/")?.takeIf(String::isNotEmpty) }
            .distinct()
            .sorted()
    }

    private fun textOf(message: JSONObject): String = when (val content = message.opt("content")) {
        is String -> content
        is JSONArray -> (0 until content.length()).joinToString("") { content.optJSONObject(it)?.optString("text").orEmpty() }
        else -> ""
    }

    private fun request(path: String, body: JSONObject?): Any? {
        val http = URL("${connection.baseUrl}/$path").openConnection() as HttpURLConnection
        try {
            // Une redirection pourrait envoyer la clé à un autre serveur.
            http.instanceFollowRedirects = false
            http.connectTimeout = 15_000
            http.readTimeout = readTimeoutMillis
            http.setRequestProperty("Accept", "application/json")
            if (connection.apiKey.isNotEmpty()) http.setRequestProperty("Authorization", "Bearer ${connection.apiKey}")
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
            is JSONObject -> error.optString("message")
            is String -> error
            else -> root?.optString("message")
        }
        return message?.takeIf { it.isNotBlank() }
            ?.let { if (connection.apiKey.isEmpty()) it else it.replace(connection.apiKey, "•••") }
            ?.take(300)
    }
}
