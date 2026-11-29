package com.trastealabs.tiempo.refresh

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.glance.appwidget.updateAll
import com.trastealabs.tiempo.widget.WeatherWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Alarma de respaldo (encola un refresco y repinta los widgets), alarma de medianoche (solo repinta), alarma de la hora de la
 * notificación de la mañana (encola `MorningWorker`, 018 P2) y vuelta a poner las alarmas tras reiniciar el móvil o actualizar la app.
 */
class RefreshAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH -> {
                RefreshScheduler.enqueueNow(context, RefreshOrigin.ALARM)
                RefreshScheduler.scheduleBackupAlarm(context)
                // El móvil da a una alarma no exacta un margen según lo que falta (en el OPPO, hasta 1 h);
                // rearmarla cada media hora deja el cambio de día con unos 20 min de retraso como mucho.
                RefreshScheduler.scheduleMidnightAlarm(context)
                // Y la de la mañana, por si el móvil la perdió o el huso cambió sin avisar (018 P2, H16).
                RefreshScheduler.scheduleMorningAlarm(context)
                // 024: el refresco exige red y sin ella no corre; el widget se repinta igual, con lo guardado, para que las
                // horas avancen y la etiqueta diga que el dato es viejo. Con red, el refresco lo repinta otra vez al guardar.
                repaint(context)
            }
            ACTION_MORNING -> {
                // Primero la de mañana, para que un fallo al encolar no deje al día siguiente sin alarma.
                RefreshScheduler.scheduleMorningAlarm(context)
                RefreshScheduler.enqueueMorning(context)
            }
            // 025: tras un viaje (otro huso) o con la hora cambiada a mano, «hoy» y las horas del widget cambian: se repinta ya
            // y se rehacen la medianoche y la mañana con la hora nueva.
            Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED -> {
                RefreshScheduler.scheduleMorningAlarm(context)
                RefreshScheduler.scheduleMidnightAlarm(context)
                repaint(context)
            }
            ACTION_MIDNIGHT -> {
                RefreshScheduler.scheduleMidnightAlarm(context)
                repaint(context)
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> RefreshScheduler.schedule(context)
        }
    }

    /** Repinta los widgets con lo guardado (nunca descarga), fuera del hilo principal y con el receptor vivo hasta acabar. */
    private fun repaint(context: Context) {
        // Fuera de un envío de verdad (los tests llaman a onReceive a mano) no hay PendingResult.
        val pending: BroadcastReceiver.PendingResult? = goAsync()
        scope.launch {
            try {
                repaintWidgets(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "No se pudieron repintar los widgets", e)
            } finally {
                pending?.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.trastealabs.tiempo.action.REFRESH"
        const val ACTION_MIDNIGHT = "com.trastealabs.tiempo.action.MIDNIGHT"
        const val ACTION_MORNING = "com.trastealabs.tiempo.action.MORNING"
        private const val TAG = "RefreshAlarmReceiver"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        /** Lo que hace «repintar»; los tests ponen el suyo para ver que se llama. */
        @VisibleForTesting
        internal var repaintWidgets: suspend (Context) -> Unit = { WeatherWidget().updateAll(it) }
    }
}
