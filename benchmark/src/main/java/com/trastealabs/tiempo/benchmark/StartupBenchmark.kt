package com.trastealabs.tiempo.benchmark

import android.content.Intent
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * M1: arranque en frío, 10 iteraciones (`sh tools/bench.sh arranque`). La demo o, con `app` (031, REN-09), MainActivity con
 * datos inventados: ahí sale además `timeToFullDisplayMs`, cuando el tiempo ya se ve y no solo el velo del principio.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Before
    fun seed() {
        if (!measuresApp) return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        seedApp(UiDevice.getInstance(instrumentation)) {
            instrumentation.context.startActivity(mainIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    @Test
    fun arranque() = rule.measureRepeated(
        packageName = APP_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilation(),
        iterations = 10,
        startupMode = StartupMode.COLD,
        setupBlock = {
            // ColorOS retiene el proceso al matarlo: repetir hasta que no quede ninguno (si no, el arranque no es en frío).
            // Hasta ver el proceso parado dos veces seguidas, con un segundo entre ellas.
            var tries = 0
            var quiet = 0
            while (quiet < 2 && tries++ < 30) {
                pressHome()
                killProcess()
                Thread.sleep(1000)
                quiet = if (device.executeShellCommand("pidof $APP_PACKAGE").isBlank()) quiet + 1 else 0
            }
        },
    ) {
        startActivityAndWait(if (measuresApp) mainIntent() else demoIntent())
        if (measuresApp) device.waitForIdle()
    }
}
