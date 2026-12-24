package com.trastealabs.tiempo.benchmark

import android.content.Intent
import android.os.Build
import androidx.benchmark.macro.CompilationMode
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

const val APP_PACKAGE = "com.trastealabs.tiempo.dev"   // «Tiempo dev» (017)

/** Lo que pide `tools/bench.sh` con `-e`: la escena de la demo, si se mide la app de verdad y si va sin perfil. */
private fun arg(name: String): String? = InstrumentationRegistry.getArguments().getString(name)

/** 031 (REN-09): `-e target app` mide MainActivity con datos inventados en vez de la demo. */
val measuresApp: Boolean get() = arg("target") == "app"

/**
 * 031: con `-e compile none`, sin nada compilado, como en el móvil de quien acaba de instalar el APK de GitHub. Antes de
 * Android 14 el Macrobenchmark lo consigue desinstalando la app, y se llevaría sus datos: ahí se niega.
 */
fun compilation(): CompilationMode {
    if (arg("compile") != "none") return CompilationMode.DEFAULT
    check(Build.VERSION.SDK_INT >= 34) { "Sin perfil, solo desde Android 14: antes habría que desinstalar la app" }
    return CompilationMode.None()
}

/** La demo con un cielo fijo y nada más (plan 012); la escena, con `-e scene FOG` (031). */
fun demoIntent(): Intent = Intent()
    .setClassName(APP_PACKAGE, "com.trastealabs.tiempo.demo.DemoActivity")
    .putExtra("scene", arg("scene") ?: "RAIN")

/** La app de verdad, como la abre su icono. */
fun mainIntent(): Intent = Intent(Intent.ACTION_MAIN)
    .addCategory(Intent.CATEGORY_LAUNCHER)
    .setClassName(APP_PACKAGE, "com.trastealabs.tiempo.ui.MainActivity")

/**
 * Deja «Tiempo dev» lista para abrir la app de verdad (031): un `snapshot.json` inventado (el de `DemoReceiver`), el
 * permiso de ubicación y el consejo de la batería ya visto. Solo la versión de desarrollo, nunca la de uso diario.
 */
fun seedApp(device: UiDevice, start: () -> Unit) {
    listOf("ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION").forEach {
        device.executeShellCommand("pm grant $APP_PACKAGE android.permission.$it")
    }
    val scene = arg("scene") ?: "SUN_MILD"
    device.executeShellCommand(
        "am broadcast --include-stopped-packages -a com.trastealabs.tiempo.debug.DEMO " +
            "-n $APP_PACKAGE/com.trastealabs.tiempo.demo.DemoReceiver --es scene $scene",
    )
    Thread.sleep(3_000)
    start()
    device.wait(Until.findObject(By.text("Ahora no")), 5_000)?.click()
    device.waitForIdle()
}

/** Toca lo primero que case con [selector]; si no sale en 10 s, lo dice en vez de seguir a ciegas. */
fun tap(device: UiDevice, what: String, selector: BySelector) {
    checkNotNull(device.wait(Until.findObject(selector), 10_000)) { "No encuentro $what" }.click()
    device.waitForIdle()
}

fun describedAs(regex: String): BySelector = By.pkg(APP_PACKAGE).desc(Pattern.compile(regex, Pattern.DOTALL))

/** Dos pasadas abajo y dos arriba por el centro de la pantalla, como `medir.sh desplazar`. */
fun scrollMain(device: UiDevice) {
    val x = device.displayWidth / 2
    val low = device.displayHeight * 75 / 100
    val high = device.displayHeight * 30 / 100
    repeat(2) {
        device.swipe(x, low, x, high, 40)   // 40 pasos ≈ 300 ms
        device.waitForIdle()
    }
    repeat(2) {
        device.swipe(x, high, x, low, 40)
        device.waitForIdle()
    }
}
