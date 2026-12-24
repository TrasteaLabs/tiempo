package com.trastealabs.tiempo.benchmark

import android.content.Intent
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * El perfil (031, REN-01), con dos recorridos por la app de verdad y datos inventados (`sh tools/bench.sh perfil`, solo en
 * el emulador). Antes solo miraba la demo, y la mayoría de sus reglas no existían en la app publicada.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Before
    fun seed() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        seedApp(UiDevice.getInstance(instrumentation)) {
            instrumentation.context.startActivity(mainIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Abrir la app hasta ver el tiempo: lo que va además en el perfil de arranque (cómo se ordena el código en el APK). */
    @Test
    fun arranque() = rule.collect(packageName = APP_PACKAGE, includeInStartupProfile = true) {
        pressHome()
        startActivityAndWait(mainIntent())
        device.waitForIdle()
    }

    /** Lo que se toca a diario: desplazar, abrir un día y pasar al siguiente, Ajustes y Sitios. */
    @Test
    fun recorrido() = rule.collect(packageName = APP_PACKAGE, includeInStartupProfile = false) {
        pressHome()
        startActivityAndWait(mainIntent())
        device.waitForIdle()
        scrollMain(device)
        tap(device, "el engranaje", describedAs("Ajustes.*"))
        scrollMain(device)
        device.pressBack()
        device.waitForIdle()
        tap(device, "el nombre del sitio", describedAs(".*Cambiar de sitio"))
        scrollMain(device)
        device.pressBack()
        device.waitForIdle()
        val x = device.displayWidth / 2
        device.swipe(x, device.displayHeight * 75 / 100, x, device.displayHeight * 30 / 100, 40)
        device.waitForIdle()
        tap(device, "la fila de hoy", describedAs("Hoy[:,] .*máxima.*"))
        val y = device.displayHeight * 60 / 100
        device.swipe(device.displayWidth * 85 / 100, y, device.displayWidth * 15 / 100, y, 20)
        device.waitForIdle()
        device.pressBack()
        device.waitForIdle()
    }
}
