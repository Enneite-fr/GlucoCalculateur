package com.example.glucocalculateur.photo

import org.junit.Assert.assertEquals
import org.junit.Test

class AiAddressTest {
    private fun valid(url: String) = AiAddress.Result.Valid(url)

    @Test
    fun completesAndCleansAddress() {
        assertEquals(valid("http://192.168.1.20:11434/v1"), AiAddress.check(" http://192.168.1.20:11434/ "))
        assertEquals(valid("https://exemple.fr/api/v1"), AiAddress.check("https://exemple.fr/api/v1/chat/completions"))
    }

    @Test
    fun allowsHttpOnlyOnLocalNetwork() {
        listOf("http://10.0.0.2:1/v1", "http://172.20.0.1/v1", "http://100.100.1.1/v1", "http://nas.local/v1", "http://serveur/v1", "http://[fd00::1]/v1")
            .forEach { assertEquals(valid(it), AiAddress.check(it)) }
        listOf("http://exemple.fr/v1", "http://8.8.8.8/v1", "http://172.32.0.1/v1", "http://10.exemple.fr/v1")
            .forEach { assertEquals(it, AiAddress.Result.Insecure, AiAddress.check(it)) }
    }

    @Test
    fun rejectsInvalidAddresses() {
        listOf("", "192.168.1.20:11434", "ftp://nas.local", "https://", "https://a b", "https://moi:secret@exemple.fr/v1")
            .forEach { assertEquals(it, AiAddress.Result.Invalid, AiAddress.check(it)) }
    }
}
