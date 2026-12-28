package com.example.glucocalculateur.photo

import com.example.glucocalculateur.photo.PlateAnalysisException.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiProviderTest {
    @Test
    fun productIdCompletesInfomaniakAddress() {
        val url = AiProvider.INFOMANIAK.urlFor(" 12345 ")
        assertEquals("https://api.infomaniak.com/2/ai/12345/openai/v1", url)
        listOf("", "12a", "1/../2").forEach { assertNull(it, AiProvider.INFOMANIAK.urlFor(it)) }
        assertEquals(listOf(AiProvider.INFOMANIAK), AiProvider.entries.filter { it.needsProductId })
    }

    /** OVHcloud sans clé attend une confirmation : il ne doit pas être activé par mégarde. */
    @Test
    fun onlyConfirmedServicesAreOffered() {
        assertEquals(emptyList<AiProvider>(), AiProvider.inGroup(AiProvider.Group.TRIAL))
        assertTrue(AiProvider.LUMO in AiProvider.inGroup(AiProvider.Group.GUIDED))
    }

    @Test
    fun everyKeyServiceIsGuidedOverHttps() {
        AiProvider.entries.filter { it.needsKey }.forEach { provider ->
            assertTrue(provider.name, provider.steps.isNotEmpty() && provider.privacyUrl != null && provider.accountUrl != null)
            (provider.steps.map { it.url } + provider.baseUrl + listOfNotNull(provider.privacyUrl, provider.accountUrl)).forEach { assertTrue(it, it.startsWith("https://")) }
        }
    }

    @Test
    fun errorsAlwaysOfferAUsefulButton() {
        assertEquals(AiFix.PASTE_KEY, fixFor(Reason.INVALID_KEY, AiProvider.MISTRAL))
        assertEquals(AiFix.OPEN_ACCOUNT, fixFor(Reason.PAYMENT, AiProvider.MISTRAL))
        assertEquals(AiFix.SEE_HELP, fixFor(Reason.FORBIDDEN, AiProvider.INFOMANIAK))
        assertEquals(AiFix.CHOOSE_MODEL, fixFor(Reason.MODEL_NOT_FOUND, AiProvider.MISTRAL))
        assertEquals(AiFix.RETRY, fixFor(Reason.OFFLINE, AiProvider.MISTRAL))
        // Un serveur personnel n'a ni compte ni page d'aide.
        assertEquals(AiFix.RETRY, fixFor(Reason.PAYMENT, AiProvider.CUSTOM))
        assertEquals(AiFix.RETRY, fixFor(Reason.FORBIDDEN, AiProvider.CUSTOM))
    }

    /** Ces noms servent de clés d'enregistrement : les changer déconnecterait les utilisateurs. */
    @Test
    fun providersOfVersion140KeepTheirNames() {
        listOf("GEMINI", "OPENAI", "MISTRAL", "CLAUDE", "CUSTOM").forEach { AiProvider.valueOf(it) }
    }
}
