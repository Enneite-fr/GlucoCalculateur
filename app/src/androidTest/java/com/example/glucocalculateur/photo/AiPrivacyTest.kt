package com.example.glucocalculateur.photo

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.glucocalculateur.R
import com.example.glucocalculateur.photo.PlateAnalysisException.Reason
import com.google.mlkit.common.sdkinternal.MlKitContext
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** Ce qui ne doit jamais sortir du téléphone sans l'accord de l'utilisateur. */
@RunWith(AndroidJUnit4::class)
class AiPrivacyTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefsName = "connexion_ia_test"
    private val store = AiConnectionStore(context, prefsName)

    @After
    fun tearDown() = store.clear()

    @Test
    fun nothingIsSentBeforeConsent() {
        // Pas getLoopbackAddress() : sur Android, elle désigne l'adresse IPv6 ::1.
        ServerSocket(0, 5, InetAddress.getByName("127.0.0.1")).use { server ->
            val requests = AtomicInteger()
            thread(isDaemon = true) {
                runCatching {
                    while (true) server.accept().use { requests.incrementAndGet() }
                }
            }
            fun connection(path: String) =
                AiConnection(AiProvider.CUSTOM, "http://127.0.0.1:${server.localPort}/$path", "cle", "modele")
            val analyzer = ConnectedAnalyzer(context, store)
            val photo = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            fun failure(): Reason = assertThrows(PlateAnalysisException::class.java) {
                runBlocking { analyzer.analyze(photo, "Consigne") }
            }.reason

            store.save(connection("v1"))
            assertEquals(Reason.NO_CONSENT, failure())
            assertEquals(0, requests.get())

            // Avec l'accord, la requête part (ce faux serveur raccroche aussitôt).
            analyzer.giveConsent()
            assertEquals(Reason.NETWORK, failure())
            val sent = requests.get()
            assertFalse(sent == 0)

            // Une autre adresse demande un nouvel accord.
            store.save(connection("v2"))
            assertEquals(Reason.NO_CONSENT, failure())
            assertEquals(sent, requests.get())
        }
    }

    @Test
    fun keyIsEncryptedAndErasable() {
        store.save(AiConnection(AiProvider.MISTRAL, AiProvider.MISTRAL.baseUrl, "cle-tres-secrete", "modele"))
        assertEquals("cle-tres-secrete", AiConnectionStore(context, prefsName).find(AiProvider.MISTRAL)?.apiKey)
        val stored = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).all.values.joinToString()
        assertFalse(stored.contains("cle-tres-secrete"))

        store.giveConsent(store.active.value!!)
        store.forget(AiProvider.MISTRAL)
        assertNull(store.find(AiProvider.MISTRAL))
        assertEquals(emptySet<String>(), AiConnectionStore(context, prefsName).consents.value)
    }

    /** Une clé ne part qu'à l'adresse de la fiche, même si le fichier de réglages est modifié. */
    @Test
    fun knownServiceAddressIsNeverReadFromSettings() {
        store.save(AiConnection(AiProvider.MISTRAL, "https://exemple.invalid/v1", "cle", "modele"))
        assertEquals(AiProvider.MISTRAL.baseUrl, AiConnectionStore(context, prefsName).find(AiProvider.MISTRAL)?.baseUrl)
    }

    /** Clés, accords et réglages de l'IA sont exclus du compte Google et du transfert vers un autre téléphone. */
    @Test
    fun aiSettingsAreExcludedFromEveryBackup() {
        assertEquals(1, exclusions(R.xml.backup_rules))
        assertEquals(2, exclusions(R.xml.data_extraction_rules))
    }

    private fun exclusions(rules: Int): Int = context.resources.getXml(rules).use { xml ->
        var count = 0
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType == XmlPullParser.START_TAG && xml.name == "exclude" &&
                xml.getAttributeValue(null, "domain") == "sharedpref" &&
                xml.getAttributeValue(null, "path") == "connexion_ia.xml"
            ) count++
        }
        count
    }

    /** ML Kit envoie des mesures à Google : il ne doit pas démarrer avec l'application. */
    @Test
    fun mlKitDoesNotStartWithTheApp() {
        val providers = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PROVIDERS).providers.orEmpty()
        assertFalse(providers.any { it.name.contains("mlkit", ignoreCase = true) })
        GeminiNano.mayBeAvailable(context)
        assertThrows(IllegalStateException::class.java) { MlKitContext.getInstance() }
    }
}
