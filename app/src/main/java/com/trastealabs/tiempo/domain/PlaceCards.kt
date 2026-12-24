package com.trastealabs.tiempo.domain

import java.time.ZoneId

/** Lo que pinta una postal de la pantalla Sitios (006). */
data class PlaceCardModel(
    val ref: PlaceRef,
    val name: String,
    /**
     * La foto de su fondo: la que le toca por su tiempo, momento y temperatura ([skyPhotoNow], la misma regla que la
     * principal). null = sin datos o sin permiso: postal de cristal sin foto.
     */
    val photo: SkyPhoto?,
    /** El cielo de ahora; la pantalla lo pasa a texto con los mismos textos que la principal. */
    val sky: Sky?,
    val temp: Int?,
    val max: Int?,
    val min: Int?,
    /** [dataAgeLabel]: solo si el dato tiene más de 30 min. */
    val ageLabel: String?,
    /** "01:20" si el sitio tiene otro desfase que el móvil; si no, null. */
    val localTime: String?,
    /** Solo en «donde estoy». */
    val noPermission: Boolean,
    /** El sitio que se ve: borde de 2 dp. */
    val isShown: Boolean,
    /** 031: `true` si allí es de día: la postal lleva el color de su tiempo; de noche y en la hora dorada, su foto. */
    val daylight: Boolean = true,
    /** 031: `true` si allí es de noche: el icono del cielo es el de noche. */
    val night: Boolean = false,
)

fun placeCard(
    ref: PlaceRef,
    name: String,
    stored: StoredState,
    now: Long,
    phoneZone: ZoneId,
    shown: Boolean,
    noPermission: Boolean,
): PlaceCardModel {
    val snapshot = stored.snapshot
        ?: return PlaceCardModel(ref, name, null, null, null, null, null, null, null, noPermission, shown)
    val zone = ZoneId.of(snapshot.zoneId)
    val moment = momentNow(snapshot, now)
    // 031 (SIT-03): con la temperatura de ahora dentro, como en la principal: nunca «−5°» con «Mín −3°».
    val maxMin = today(snapshot, now)?.let { shownMaxMin(it, snapshot.current.temperatureC) }
    return PlaceCardModel(
        ref = ref,
        name = name,
        photo = if (noPermission) null else skyPhotoNow(snapshot, now),
        sky = skyOf(snapshot.current.weatherCode),
        temp = shownDegrees(snapshot.current.temperatureC),
        max = maxMin?.first,
        min = maxMin?.second,
        ageLabel = dataAgeLabel(snapshot.fetchedAt, now, zone),
        localTime = if (otherOffset(now, zone, phoneZone)) clockAt(now, zone) else null,
        noPermission = noPermission,
        isShown = shown,
        daylight = moment == DayMoment.DAY,
        night = moment == DayMoment.NIGHT,
    )
}
