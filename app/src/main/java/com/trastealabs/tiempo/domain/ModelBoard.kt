package com.trastealabs.tiempo.domain

// Modelos en la página del día (H9 de la 004; la frase y la gráfica, del 030).

private val ModelDay.wet get() = precipMm >= RAIN_MM

/** Sin llegar a [RAIN_MM], medio milímetro que la fila enseña: ni «un día seco» ni «no ven lluvia» (030). */
private val ModelDay.almostDry get() = !wet && precipMm >= 0.5

/** H9. Divididos, con la regla de la frase del 003: lluvia empatada (n ≥ 2), 3 o más que se apartan, o todos (n ≥ 2). */
fun modelsDivided(verdicts: List<ModelVerdict>): Boolean {
    val n = verdicts.size
    val wet = verdicts.count { it.day.wet }
    val apart = verdicts.count { it.off }
    return (n >= 2 && wet * 2 == n) || apart >= 3 || (n >= 2 && apart == n)
}

/** H9. Cada modelo con si va atenuado: se aparta y no van divididos. En el orden de [models]. */
fun dimmedModels(models: List<ModelDay>): List<Pair<ModelVerdict, Boolean>> {
    val verdicts = modelVerdicts(models)
    val divided = modelsDivided(verdicts)
    return verdicts.map { it to (it.off && !divided) }
}

/** El modelo dicho en medio de una frase: «el francés». */
private val WeatherModel.spokenName get() = "el " + country.lowercase()

private fun names(models: List<ModelVerdict>): String = models.joinToString(" y ") { it.day.model.spokenName }

/** «de 22 a 24°», con las máximas que se ven; si todas son la misma, «con 22°». */
private fun maximaText(models: List<ModelDay>): String {
    val maxima = models.map { shownDegrees(it.maxC) }
    val (low, high) = maxima.min() to maxima.max()
    return if (low == high) "con ${degreesText(low)}" else "de ${degreesText(low).removeSuffix("°")} a ${degreesText(high)}"
}

/**
 * 030: lo que dicen los modelos de un día, en una frase; la gráfica de debajo da las cifras. null si ninguno llega a ese día.
 * «Los 6 modelos coinciden en un día seco, de 22 a 24°», «5 de 6 no ven lluvia; el francés sí, 2,8 mm», «Los 6 modelos ven
 * un día seco; el francés se queda en 17°» o «Los modelos van divididos, 3 ven lluvia y 2 no, de 18 a 23°».
 */
fun modelsPhrase(models: List<ModelDay>): String? {
    val n = models.size
    if (n == 0) return null
    val wet = models.count { it.wet }
    if (n == 1) return "Solo llega un modelo, ${models[0].model.spokenName}, ${if (wet == 1) "con lluvia" else "sin lluvia"} y ${degreesText(shownDegrees(models[0].maxC))}"
    val verdicts = modelVerdicts(models)
    val sameSky = wet == 0 || wet == n
    val some = models.any { it.almostDry }
    val day = if (wet == 0) (if (some) "un día casi seco" else "un día seco") else "un día con lluvia"
    val all = "Los $n modelos"
    if (modelsDivided(verdicts)) {
        return if (sameSky) {
            "$all ven $day, pero van ${maximaText(models)}"
        } else {
            "Los modelos van divididos, $wet ${if (wet == 1) "ve" else "ven"} lluvia y ${n - wet} no, ${maximaText(models)}"
        }
    }
    val rainOff = verdicts.filter { it.rainOff }
    val maxOff = verdicts.filter { it.maxOff }
    return when {
        rainOff.isNotEmpty() -> {
            val offWet = rainOff[0].day.wet
            val mm = rainOff.singleOrNull()?.takeIf { offWet }?.let { ", ${mmText(it.day.precipMm)}" }.orEmpty()
            "${n - rainOff.size} de $n ${if (offWet) (if (some) "apenas ven lluvia" else "no ven lluvia") else "ven lluvia"}; ${names(rainOff)} ${if (offWet) "sí" else if (rainOff.any { it.day.almostDry }) "apenas" else "no"}$mm"
        }
        maxOff.size == 1 -> {
            val off = maxOff[0].day
            val rest = models.filter { it !== off }.map { it.maxC }.average()
            "$all ven $day; ${off.model.spokenName} ${if (off.maxC < rest) "se queda en" else "sube a"} ${degreesText(shownDegrees(off.maxC))}"
        }
        maxOff.isNotEmpty() -> "$all ven $day; ${names(maxOff)} se apartan en la máxima"
        else -> "$all coinciden en $day, ${maximaText(models)}"
    }
}

/**
 * 030: el pie, con las simulaciones: «Y de 122 simulaciones, el 100 % sin lluvia» (sin modelos, sin la «Y»). El lado que
 * gana, truncado; al 50 %, «sin lluvia». null sin simulaciones.
 */
fun simulationsText(day: DayReliability): String? {
    if (day.scenarios <= 0) return null
    val dry = day.scenarios - day.wetScenarios
    val side = maxOf(dry, day.wetScenarios) * 100 / day.scenarios
    val start = if (day.models.isEmpty()) "De" else "Y de"
    return "$start ${day.scenarios} simulaciones, el $side % ${if (dry >= day.wetScenarios) "sin lluvia" else "con lluvia"}"
}

/** El ancho mínimo de la escala de máximas: con menos, un acuerdo casi total parecería dispersión (030). */
private const val MIN_SCALE = 8.0

/** La escala común de la gráfica de modelos: todas las máximas y la que se ve, con 1° de aire a cada lado. */
fun modelScale(maxima: List<Double>): ClosedFloatingPointRange<Double> {
    val low = maxima.min() - 1
    val high = maxima.max() + 1
    val extra = ((MIN_SCALE - (high - low)) / 2).coerceAtLeast(0.0)
    return (low - extra)..(high + extra)
}

/** Una fila de la gráfica como la lee TalkBack: «Francés, 17 grados, 2,8 mm, se aparta del resto». */
fun modelSpoken(model: ModelDay, dimmed: Boolean): String = listOfNotNull(
    model.model.country,
    "${shownDegrees(model.maxC)} grados",
    if (model.precipMm >= RAIN_MM_SHOWN) mmText(model.precipMm) else "sin lluvia",
    "se aparta del resto".takeIf { dimmed },
).joinToString(", ")
