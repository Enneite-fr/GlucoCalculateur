package com.example.glucocalculateur.photo

import com.example.glucocalculateur.photo.PlateAnalysisException.Reason
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class AiClientTest {
    private val server = ServerSocket(0, 5, InetAddress.getLoopbackAddress())
    private var requestHead = ""
    private var requestBody = ""

    @After
    fun tearDown() = server.close()

    /** Répond une fois avec [status] et [body], puis renvoie un client connecté à ce faux serveur. */
    private fun client(
        status: Int,
        body: String,
        provider: AiProvider = AiProvider.CUSTOM,
        key: String = "cle-secrete",
        headers: String = "",
        model: String = "modele"
    ): AiClient {
        thread(isDaemon = true) {
            server.accept().use { socket ->
                val input = socket.getInputStream()
                val head = StringBuilder()
                while (!head.endsWith("\r\n\r\n")) head.append(input.read().toChar())
                requestHead = head.toString()
                val length = Regex("(?i)content-length: (\\d+)").find(head)?.groupValues?.get(1)?.toInt() ?: 0
                requestBody = String(input.readNBytes(length))
                val bytes = body.toByteArray()
                socket.getOutputStream().apply {
                    write("HTTP/1.1 $status X\r\nLocation: http://127.0.0.1:1/\r\n${headers}Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    write(bytes)
                    flush()
                }
            }
        }
        return AiClient(AiConnection(provider, "http://127.0.0.1:${server.localPort}/v1", key, model), readTimeoutMillis = 5_000)
    }

    private fun failure(block: () -> Unit): PlateAnalysisException {
        try {
            block()
        } catch (e: PlateAnalysisException) {
            return e
        }
        fail("Une erreur était attendue")
        error("inaccessible")
    }

    private fun sentImage() = JSONObject(requestBody).getJSONArray("messages").getJSONObject(0)
        .getJSONArray("content").getJSONObject(1).get("image_url")

    @Test
    fun sendsPhotoAndReadsAnswer() {
        val answer = client(200, """{"choices":[{"message":{"content":"riz ; cuit ; 150 ; 28"}}]}""")
            .describe(byteArrayOf(1, 2, 3), "Consigne")
        assertEquals("riz ; cuit ; 150 ; 28", answer)
        assertTrue(requestHead.startsWith("POST /v1/chat/completions "))
        assertTrue(requestHead.contains("Authorization: Bearer cle-secrete"))
        assertEquals("modele", JSONObject(requestBody).getString("model"))
        assertEquals("data:image/jpeg;base64,AQID", (sentImage() as JSONObject).getString("url"))
    }

    @Test
    fun mistralUsesPlainStringAndMayAnswerInParts() {
        val answer = client(200, """{"choices":[{"message":{"content":[{"type":"text","text":"a"},{"type":"text","text":"b"}]}}]}""", AiProvider.MISTRAL)
            .describe(byteArrayOf(1, 2, 3), "Consigne")
        assertEquals("ab", answer)
        assertEquals("data:image/jpeg;base64,AQID", sentImage())
    }

    /** Au niveau par défaut, Gemini 4 Hydrogen dépasse le délai de réponse. */
    @Test
    fun onlyRecentGeminiModelsReasonLess() {
        fun effortSent(provider: AiProvider, model: String): String {
            client(200, """{"choices":[{"message":{"content":"a"}}]}""", provider, model = model).describe(byteArrayOf(1), "")
            return JSONObject(requestBody).optString("reasoning_effort")
        }
        assertEquals("low", effortSent(AiProvider.GEMINI, "gemini-4-hydrogen"))
        assertEquals("low", effortSent(AiProvider.GEMINI, "gemini-helium"))
        assertEquals("", effortSent(AiProvider.GEMINI, "gemini-3.5-flash"))
        assertEquals("", effortSent(AiProvider.CUSTOM, "gemini-4-hydrogen"))
    }

    @Test
    fun retriesOnlyWhenServiceIsOverloaded() = runBlocking {
        var calls = 0
        suspend fun reasonAfterRetries(reason: Reason): Reason? {
            calls = 0
            return try {
                retryWhenOverloaded(listOf(0, 0)) { calls++; throw PlateAnalysisException(reason) }
            } catch (e: PlateAnalysisException) {
                e.reason
            }
        }
        assertEquals(Reason.SERVICE_DOWN, reasonAfterRetries(Reason.SERVICE_DOWN))
        assertEquals(3, calls)
        assertEquals(Reason.INVALID_KEY, reasonAfterRetries(Reason.INVALID_KEY))
        assertEquals(1, calls)
        calls = 0
        assertEquals("riz", retryWhenOverloaded(listOf(0, 0)) { if (++calls < 2) throw PlateAnalysisException(Reason.SERVICE_DOWN) else "riz" })
    }

    @Test
    fun claudeUsesItsOwnFormat() {
        val answer = client(
            200,
            """{"content":[{"type":"thinking","thinking":"","signature":"x"},{"type":"text","text":"riz ; cuit ; 150 ; 28"}],"stop_reason":"end_turn"}""",
            AiProvider.CLAUDE
        ).describe(byteArrayOf(1, 2, 3), "Consigne")
        assertEquals("riz ; cuit ; 150 ; 28", answer)
        assertTrue(requestHead.startsWith("POST /v1/messages "))
        assertTrue(requestHead.contains("x-api-key: cle-secrete"))
        assertTrue(requestHead.contains("anthropic-version: "))
        assertFalse(requestHead.contains("Authorization"))
        val body = JSONObject(requestBody)
        assertTrue(body.getInt("max_tokens") > 0)
        val image = body.getJSONArray("messages").getJSONObject(0).getJSONArray("content").getJSONObject(0)
        assertEquals("image/jpeg", image.getJSONObject("source").getString("media_type"))
        assertEquals("AQID", image.getJSONObject("source").getString("data"))
    }

    @Test
    fun claudeRefusalAndErrorsAreExplained() {
        val refusal = failure {
            client(200, """{"content":[],"stop_reason":"refusal","stop_details":{"type":"refusal","explanation":null}}""", AiProvider.CLAUDE)
                .describe(byteArrayOf(1), "")
        }
        assertEquals(Reason.REJECTED, refusal.reason)
        assertEquals(null, refusal.message)
        val overloaded = failure {
            client(529, """{"type":"error","error":{"type":"overloaded_error","message":"Overloaded"}}""", AiProvider.CLAUDE).listModels()
        }
        assertEquals(Reason.SERVICE_DOWN, overloaded.reason)
        assertEquals("Overloaded", overloaded.message)
    }

    @Test
    fun listsModelsWithoutKey() {
        val models = client(200, """{"data":[{"id":"models/b"},{"id":"a"}]}""", key = "").listModels()
        assertEquals(listOf("a", "b"), models)
        assertTrue(requestHead.startsWith("GET /v1/models "))
        assertFalse(requestHead.contains("Authorization"))
    }

    @Test
    fun hidesModelsThatCannotReadImages() {
        val listed = client(
            200,
            """{"data":[{"id":"texte","capabilities":["chat"]},{"id":"lumo","capabilities":["chat","vision"]},
                {"id":"sourd","capabilities":{"vision":false}},{"id":"mistral","capabilities":{"vision":true}},
                {"id":"ancien","capabilities":{"image_input":{"supported":false}}},{"id":"inconnu"}]}"""
        ).listModels()
        assertEquals(listOf("inconnu", "lumo", "mistral"), listed)
        // Si aucun modèle ne déclare la lecture d'images, l'utilisateur garde la liste entière.
        assertEquals(listOf("a"), client(200, """{"data":[{"id":"a","capabilities":["chat"]}]}""").listModels())
    }

    @Test
    fun ignoresReasoningAndReadsInfomaniakErrors() {
        val answer = client(200, """{"choices":[{"message":{"content":"<think>pain ; cuit ; 1 ; 1</think>riz ; cuit ; 150 ; 28"}}]}""")
            .describe(byteArrayOf(1), "")
        assertEquals("riz ; cuit ; 150 ; 28", answer)
        val error = failure {
            client(401, """{"result":"error","error":{"code":"not_authorized","description":"Accès refusé"}}""").listModels()
        }
        assertEquals("Accès refusé", error.message)
    }

    @Test
    fun explainsErrorsWithoutShowingKey() {
        val error = failure { client(401, """{"error":{"message":"Bad key cle-secrete"}}""").listModels() }
        assertEquals(Reason.INVALID_KEY, error.reason)
        assertEquals("Bad key •••", error.message)
    }

    @Test
    fun readsGeminiErrorList() {
        val error = failure { client(429, """[{"error":{"message":"Quota"}}]""").describe(byteArrayOf(1), "") }
        assertEquals(Reason.RATE_LIMIT, error.reason)
        assertEquals("Quota", error.message)
        val badKey = failure { client(400, """[{"error":{"message":"API key not valid."}}]""").listModels() }
        assertEquals(Reason.INVALID_KEY, badKey.reason)
    }

    @Test
    fun eachStatusHasItsOwnReason() {
        mapOf(
            401 to Reason.INVALID_KEY, 402 to Reason.PAYMENT, 403 to Reason.FORBIDDEN, 404 to Reason.MODEL_NOT_FOUND,
            429 to Reason.RATE_LIMIT, 500 to Reason.SERVICE_DOWN, 503 to Reason.SERVICE_DOWN, 422 to Reason.REJECTED
        ).forEach { (status, reason) -> assertEquals("$status", reason, failure { client(status, "").test() }.reason) }
        val noCredit = failure { client(429, """{"error":{"message":"Quota","code":"insufficient_quota"}}""").test() }
        assertEquals(Reason.PAYMENT, noCredit.reason)
    }

    @Test
    fun waitsAsLongAsTheServiceAsks() {
        assertEquals(12, failure { client(429, "", headers = "Retry-After: 12\r\n").test() }.retryAfterSeconds)
        assertEquals(60, failure { client(429, "").test() }.retryAfterSeconds)
        assertEquals(null, failure { client(503, "", headers = "Retry-After: 12\r\n").test() }.retryAfterSeconds)
    }

    @Test
    fun keyTestSendsNoPhoto() {
        client(200, """{"choices":[{"message":{"content":"OK"}}]}""").test()
        assertTrue(requestHead.startsWith("POST /v1/chat/completions "))
        assertFalse(requestBody.contains("image"))
    }

    @Test
    fun trialWithoutKeySendsNoAuthorization() {
        client(200, """{"choices":[{"message":{"content":"riz"}}]}""", AiProvider.OVHCLOUD_FREE, key = "").describe(byteArrayOf(1), "")
        assertFalse(requestHead.contains("Authorization", ignoreCase = true))
    }

    @Test
    fun suggestsOnlyAModelDeclaredAbleToReadImages() {
        val suggested = client(200, """{"data":[{"id":"a"},{"id":"b","capabilities":{"vision":true}}]}""").suggestModel()
        assertEquals("b", suggested)
        assertEquals(null, client(200, """{"data":[{"id":"a"}]}""").suggestModel())
    }

    @Test
    fun neverFollowsRedirects() {
        assertEquals(Reason.OTHER, failure { client(302, "").listModels() }.reason)
    }

    @Test
    fun emptyAnswerAndUnreachableServerAreErrors() {
        assertEquals(Reason.OTHER, failure { client(200, """{"choices":[]}""").describe(byteArrayOf(1), "") }.reason)
        val closed = AiClient(AiConnection(AiProvider.CUSTOM, "http://127.0.0.1:1/v1", "", "m"))
        assertEquals(Reason.NETWORK, failure { closed.listModels() }.reason)
    }
}
