# 025 · Entrega

2026-11-30 · en `main` (0592375) · vuelta atrás: etiqueta `antes-025`

## Qué hace ahora
- Los widgets dicen si va a llover: «Lluvia a las 16:00», «Lluvia hasta las 13:00», «Lluvia todo el día». Usan la misma regla que el resumen de la app. En el 4×2 se ve además el % de lluvia junto a cada hora.
- Hay un widget nuevo, «Tiempo (próximos días)», que nace en 4×3: es el 4×2 con una fila de los próximos días debajo.
- Un dato viejo siempre lo dice, aunque haya aviso: aparece «Sin conexión · 08:20», o la nube tachada con la hora.
- El widget usa las mismas cifras y palabras que la app («Máx 26° · Mín 12°», el aviso con su nombre entero), sin celdas de relleno.
- El selector enseña una vista previa de verdad de cada widget, y en Pixel cada uno nace en su tamaño.
- Tocar el widget lleva a «donde estoy».

## Cómo verlo
1. Instala la beta que sale de este merge.
2. Mantén pulsado el escritorio → Widgets → Tiempo: salen los tres, cada uno con su vista previa.
3. Con datos inventados, en la versión dev: `adb shell am broadcast -a com.trastealabs.tiempo.debug.DEMO -n com.trastealabs.tiempo.dev/com.trastealabs.tiempo.demo.DemoReceiver --es scene STORM --es badge WARNING --es rain later`
   - `--es rain` admite `none|later|now|allday|chance|full`.
   - `--ei age 360` simula un dato de hace 6 h.

Capturas en `capturas/`: las de antes son `antes-2x1.jpg`, `antes-4x1.jpg` y `antes-4x2.jpg`; las de después, `despues-selector.jpg`, `despues-2x1-y-dias.jpg` y `despues-4x1.jpg`. La hoja de contactos completa (9 tamaños × 20 situaciones) se genera con `./gradlew testDebugUnitTest --tests '*WidgetSheetTest' -PwidgetSheet=<nombre>`.

## Comprobado
- `check`: «BUILD SUCCESSFUL in 3m 20s».
- En el emulador (Pixel, Android 16):
  - selector con las tres vistas previas;
  - el 4×3 colocado, que nace en 4×3;
  - aviso, dato viejo y lluvia aplicados con `DemoReceiver`;
  - el toque abre la app;
  - lo que lee TalkBack, comprobado con `uiautomator dump`.
- En la hoja de contactos: los 9 tamaños con las 20 situaciones.
- Revisión: tenía dos fallos bloqueantes y los dos están arreglados.
  - Con el extra del widget, girar el móvil devolvía a «donde estoy». Ahora solo se aplica al abrir la app.
  - En el 3×1 y el 4×1 estrechos, con aviso y dato viejo a la vez, el aviso desaparecía. Ahora la luna y el nombre ceden antes que el aviso; por debajo de 260 dp va una sola hora.
  - De paso: TalkBack ya no lee el % de lluvia en el 4×1, donde no se ve; el máx · mín no se pinta si no cabe en el hueco del medio; y hay tests nuevos de que la lluvia gana a la frase de la IA.

## Pendiente
- Del usuario: nada.
- En el móvil real (el emulador no lo ve):
  - ver los tres widgets en el OPPO, sobre todo el 4×3, y el selector de ColorOS con las vistas previas;
  - que el cambio de huso o de hora repinte el widget con ColorOS.
- Para más adelante:
  - El texto del widget no sigue la letra grande del sistema, porque es un bitmap (hallazgo 14). Propuesta: escalar los roles con `fontScale` hasta 1,3 y comprobarlo en la hoja de contactos.
  - Ningún test comprueba que el toque del widget lleve `EXTRA_OPEN_HERE` dentro de Glance: Glance no tiene un comparador de intents. Hoy se prueba la función que arma el intent.
  - Las vistas previas se regeneran a mano con `-PwidgetPreviews=1` si cambia el pintor.
  - Borrar el AVD `Tiempo025`, creado para este encargo, si ya no hace falta.

## Decisiones tomadas por el camino
- **Línea de lluvia propia del widget** (`rainSoonText` en `Summary.kt`): usa la misma regla que la de la app, pero es corta. La frase de la app («Empieza a llover hoy a las 16:00 · 6 mm») no cabe ni en el 2×1 ni en el 4×1. El plan decía reutilizarla.
- **Prioridades:** la lluvia gana a la frase de la IA, y la frase gana a la palabra del cielo.
- **Sin celda «Ahora»** en las horas: repetía la cifra grande.
- **2×1:** sin el nombre del sitio. Debajo lleva una sola línea, por este orden de prioridad: aviso, dato viejo, lluvia, máx · mín.
- **Sin recortes que confundan:** el máx · mín va entero o no va. En la lluvia, primero se quita «las» y solo después se corta la hora.
- **Umbrales:** pequeño por debajo de 200 dp de ancho; 4×1 por debajo de 130 dp de alto; con días desde 190 dp de alto. En el 4×1: 1, 2 o 3 horas según el ancho (260 / 300 dp).
- **Tamaño al nacer:** `minWidth` de 250 dp, porque el launcher de Pixel usa `minWidth` e ignora `targetCellWidth`.

## Quién hizo qué
| Bloque | Quién | Modelo |
|---|---|---|
| 1 Hoja de contactos y demo | construcción | Opus |
| 2 Recorrido | construcción | Opus |
| 3 Funcionamiento y coherencia | construcción | Opus |
| 4 Rediseño y lluvia | construcción | Opus |
| 5 Próximos días | construcción | Opus |
| 6 Selector y papeles | construcción (vistas previas, tamaños) + rutinario (DESIGN.md, CLAUDE.md) | Opus + Sonnet |
| Revisión | revisor | Opus |

Reparto por modelo (de `consumo.py`, últimos 2 días, incluye el 024): Opus 79 %, sub-Opus 16 %, sub-Sonnet 3 %, sub-Haiku 1 %, Fable 1 %.

Uso semanal: 12 % al empezar → 23 % al cerrar. El límite de 5 h quedó al 90 %.

## Para la casa
- Los espacios de los bordes en `strings.xml` (`\u0020`): `sed` en Git Bash lee `\u` como «mayúscula siguiente» y Edit no lo deja escrito; sale con Python (`chr(92)`).
