package com.example.glucocalculateur.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AiProviderTest {
    @Test
    fun productIdCompletesInfomaniakAddress() {
        val url = AiProvider.INFOMANIAK.urlFor(" 12345 ")
        assertEquals("https://api.infomaniak.com/2/ai/12345/openai/v1", url)
        assertEquals("12345", AiProvider.INFOMANIAK.productIdIn(url!!))
        listOf("", "12a", "1/../2").forEach { assertNull(it, AiProvider.INFOMANIAK.urlFor(it)) }
        assertEquals(listOf(AiProvider.INFOMANIAK), AiProvider.entries.filter { it.needsProductId })
    }

    /** Ces noms servent de clés d'enregistrement : les changer déconnecterait les utilisateurs. */
    @Test
    fun providersOfVersion140KeepTheirNames() {
        listOf("GEMINI", "OPENAI", "MISTRAL", "CLAUDE", "CUSTOM").forEach { AiProvider.valueOf(it) }
    }
}
