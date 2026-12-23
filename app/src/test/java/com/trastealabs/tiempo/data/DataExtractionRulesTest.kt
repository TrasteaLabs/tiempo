package com.trastealabs.tiempo.data

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import com.trastealabs.tiempo.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/** 029 (F19): al cambiar de móvil viajan los sitios guardados y la hora del parte de la mañana, y nada más. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DataExtractionRulesTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    /** Sección → reglas, cada una como «include file saved_places.json». */
    private fun rules(): Map<String, Set<String>> {
        val out = mutableMapOf<String, MutableSet<String>>()
        val xml = context.resources.getXml(R.xml.data_extraction_rules)
        var section = ""
        while (xml.next() != XmlPullParser.END_DOCUMENT) {
            if (xml.eventType != XmlPullParser.START_TAG) continue
            when (xml.name) {
                "cloud-backup", "device-transfer" -> section = xml.name.also { out[it] = mutableSetOf() }
                "include", "exclude" -> out.getValue(section) +=
                    "${xml.name} ${xml.getAttributeValue(null, "domain")} ${xml.getAttributeValue(null, "path")}"
            }
        }
        return out
    }

    @Test fun `de movil a movil pasan solo los sitios y la hora de la manana`() {
        assertEquals(setOf("include file saved_places.json", "include sharedpref morning.xml"), rules()["device-transfer"])
        // El nombre es el del fichero de verdad: si MorningSettings cambiara el suyo, la hora dejaría de viajar.
        MorningSettings.of(context).markSent("2026-11-16")
        assertTrue(context.getSharedPreferences("morning", Context.MODE_PRIVATE).contains("sent_day"))
    }

    @Test fun `a la nube no va nada`() {
        val cloud = rules().getValue("cloud-backup")
        assertTrue(cloud.none { it.startsWith("include") })
        for (domain in listOf("root", "file", "database", "sharedpref", "external")) {
            assertTrue(domain, "exclude $domain ." in cloud)
        }
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }
}
