package com.trastealabs.tiempo.domain

/**
 * 029: en segundo plano, con un dato de menos de esto no se descarga. Es para que el trabajo periódico y la alarma de
 * respaldo, que caen casi a la vez, no hagan dos veces lo mismo. No más de 12 min: ver [backupDelay].
 */
const val BACKGROUND_FRESH_S = 10 * 60L

/** 029: al volver a la app, lo mismo con menos de esto (deslizar descarga siempre). */
const val OPEN_FRESH_S = 3 * 60L

/** Cada cuánto se refresca en segundo plano. */
const val BACKGROUND_EVERY_S = 30 * 60L

/**
 * ¿Vale lo guardado sin volver a descargar? Solo si es bueno (el último intento no falló), con menos de [maxAge] y con una
 * edad que no sea negativa (el reloj cambió). En España, además, los avisos tienen que ser de ese refresco o de después: si
 * AEMET falló o el refresco se cortó antes de que contestara, se vuelve a pedir.
 */
fun stillFresh(stored: StoredState, now: Long, maxAge: Long): Boolean {
    val snapshot = stored.snapshot ?: return false
    if (stored.lastAttemptFailed) return false
    if (now - snapshot.fetchedAt !in 0 until maxAge) return false
    return snapshot.place.countryCode != "ES" || (snapshot.warningsFetchedAt ?: return false) >= snapshot.fetchedAt
}

/**
 * Cuánto falta para la siguiente alarma de respaldo tras saltarse un refresco: media hora desde el último dato y no desde
 * ahora. ColorOS la retrasa hasta 22 min; contando desde ahora, el dato pasaría de una hora (10 + 30 + 22).
 */
fun backupDelay(fetchedAt: Long, now: Long): Long =
    (BACKGROUND_EVERY_S - (now - fetchedAt)).coerceIn(60, BACKGROUND_EVERY_S)

/** Por qué «donde estoy» enseña el último sitio y no el de ahora (029). */
enum class LocationIssue {
    /** La app no tiene permiso de ubicación. */
    NO_PERMISSION,

    /** La ubicación del móvil está apagada. */
    OFF,

    /** Está encendida, pero el móvil no da ninguna posición. */
    NOT_FOUND,
}
