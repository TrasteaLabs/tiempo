# 025 · Recorrido de los widgets

Hecho con la hoja de contactos (`WidgetSheetTest`, `-PwidgetSheet=<nombre>`: 9 tamaños × 20 situaciones de la demo) y el emulador. «Antes» en `capturas/antes-*.jpg`.

## Hallazgos

Los 14 del plan se confirman todos en la hoja o en el código. Nuevos:

- **N1. Máx más baja que la cifra grande.** El widget usa la máxima diaria tal cual; la app, `shownMaxMin` (024: nunca una máxima menor que la temperatura de ahora). Con el mismo dato podían decir «22°» y «Máx 21°».
- **N2. Los anchos de 3 celdas caen en el 2×1.** Por debajo de 250 dp todo es «pequeño»: un 3×2 (≈ 235 × 146 dp) pinta el 2×1 en una caja enorme y un 3×1 no enseña ninguna hora.
- **N3. La lluvia de la tarde no sale.** Con lluvia a las 16:00 y son las 10:20, el 4×2 enseña hasta las 15:00 y el 4×1 hasta las 13:00: nada dice que va a llover (confirma el 12).
- **N4. «ayer 08:…» recortado** en el 4×1 sin conexión: la etiqueta cede antes que el nombre y la fecha se corta.
- **N5. La edad del dato no tiene palabras en ningún tamaño** (solo icono y hora; confirma el 7).
- **N6. El toque no vuelve a «donde estoy»** (confirma el 3): `onNewIntent` lo espera (`EXTRA_OPEN_HERE`) pero el widget abre `MainActivity` sin él.
- **N7. Cambio de huso:** `TIMEZONE_CHANGED` solo reprograma la mañana; ni repinta ni rehace la alarma de medianoche (confirma el 2). Tampoco se escucha `TIME_SET` (hora cambiada a mano).

- **N8. En el escritorio de Pixel «Tiempo» nace 2×1 y «Tiempo (grande)» 2×2** (emulador, Android 16): el selector usa `minWidth` (110 dp = 2 celdas) y no `targetCellWidth`. En el OPPO nacían 4×1 y 4×2. Se arregla con `minWidth` de 4 celdas y `minResizeWidth` pequeño.
- **N9. La vista previa del selector se corta** («Abre la app para…») y es la misma para los dos (confirma el 10).

## Criterio por tamaño (qué decide cada dato)

| Dato | Decide | 2×1 | 4×1 | 4×2 | 4×3 |
|---|---|---|---|---|---|
| Temperatura de ahora | abrigo | sí | sí | sí | sí |
| Icono del cielo | de un vistazo | sí | sí | sí | sí |
| Palabra del cielo | lo que el icono no aclara (niebla, aguanieve) | — | si no hay lluvia | si no hay lluvia ni frase | igual |
| Lluvia que viene («Lluvia a las 16:00») | paraguas | sí, manda | sí, en lugar del cielo | sí, en lugar del cielo y de la frase | igual |
| Máx · Mín | abrigo para todo el día | sí, si no hay otra cosa | sí | sí | sí |
| Horas | lo que viene, hora a hora | — | 3 (2 por debajo de 300 dp, 1 en un 3×1) | 6, sin «Ahora» | 6 |
| % de lluvia por hora | paraguas, cuándo | — | — (no cabe junto a 3 horas; lo dice la línea de lluvia) | desde 20 % | desde 20 % |
| Próximos días | planes | — | — | — | los que quepan (5 a 328 dp, hasta 7) |
| Aviso | precaución | píldora | píldora | píldora + «hasta las» | igual |
| Edad del dato | ¿me fío? | si es viejo | si es viejo | siempre (hora), con palabras si es viejo | igual |
| Sitio | dónde | — | sí | sí | sí |

- **«Ahora» fuera del 4×2:** repetía la cifra grande; se gana una hora más de previsión.
- **Sitio fuera del 2×1:** no cabe con la máxima y la mínima, y el widget es de «donde estoy». TalkBack lo sigue diciendo. Se revisa en el 026, cuando se pueda elegir el sitio.
- **Frase de la IA frente a la lluvia:** manda la lluvia, que sale de las mismas horas que se ven debajo; sin lluvia en 24 h, la frase (si la app enseña ese parte) y si no, la palabra del cielo.

## Decisiones

- **Aviso y dato viejo a la vez.** La píldora de la derecha es del aviso; si además el dato es viejo, la nube tachada y la hora van junto al sitio (en el 2×1, junto a la píldora). TalkBack dice las dos cosas.
- **Una sola forma de escribir:** «Máx 26° · Mín 12°» (la de la cabecera de la app) en todos los tamaños; horas «16:00»; edad del dato con `shortWhen` de la app («08:20», «ayer 08:20», «24/11 08:20»); porcentaje «60 %» (`percentText`); aviso con el fenómeno entero, recortado solo si no cabe.
- **Lluvia:** una regla en `domain/Summary.kt`, la misma que la línea de lluvia del Resumen de la app (lluvia desde 0,2 mm en las próximas 24 h), escrita corta: «Lluvia a las 16:00», «Lluvia hasta las 13:00», «Lluvia todo el día», «Nieve…». El % por hora, desde el 20 % (`RAIN_SHOWN_FROM`, el de la gráfica de horas).
- **Tamaños:** pequeño por debajo de 200 dp de ancho; bajo (4×1) por debajo de 130 dp de alto; con días desde 190 dp de alto. El número de horas sale del ancho.
- **2×1:** se queda (se llega encogiendo cualquiera de los tres; no tiene entrada propia en el selector): a 152 × 82 dp se leen temperatura, icono y una línea con lo que viene (aviso, lluvia o máx · mín).
- **Próximos días:** un tamaño nuevo, 4×3 («Tiempo (próximos días)»): el 4×2 y debajo los días que quepan (día, icono, máx y mín, % de lluvia si llega al 20 %).
