# 024 parte B (fondo) · Entrega

29-11-2026 · rama `encargo/024-revision-completa-b`, fusionada en `main` · vuelta atrás: etiqueta `antes-024`

## Qué hace ahora
- El widget ya no enseña un dato viejo como si fuera de ahora: con más de 90 min sin refrescar sale la píldora gris con la nube tachada y la hora del dato («07:06», «ayer 20:26»); la notificación de la mañana dice «Datos ayer, 20:26» y un aviso que empieza mañana se anuncia como «mañana». La alarma de cada 30 min repinta el widget aunque no haya red.
- Red y disco: una llamada a AEMET u Open-Meteo que se cuelga se corta al cancelar; un null suelto de Open-Meteo quita esa hora o ese día en vez de tumbar el refresco o inventar «0 mm»; las escrituras llegan al disco antes del renombrado y no se quedan a medias al cancelar; una lista de sitios que no se puede leer ya no se pisa con el siguiente sitio guardado.
- IA: las cifras bajo cero se comprueban con su signo (un «3°» con mínima de −3 se rechaza) y de la descripción de AEMET solo van al modelo las frases «etiqueta: cifra» (nunca la zona del aviso).
- Actualizador: sin el `digest` de GitHub no se baja ni se instala nada.

## Cómo verlo
1. Widget con dato viejo: `adb -s emulator-<puerto> shell am broadcast -a com.trastealabs.tiempo.debug.DEMO -n com.trastealabs.tiempo.dev/com.trastealabs.tiempo.demo.DemoReceiver --ei age 400` (o `--ei age 1200` para «ayer»).

Capturas: `widget-dato-6h.png`, `widget-dato-ayer.png`

## Comprobado
- `check`: BUILD SUCCESSFUL, 1530 tests, 0 fallos (rama, antes de fusionar).
- En el emulador (BalooMovil, solo lectura): widget 4×2 con dato de 6 h y de ayer. El 4×1 y la notificación, por tests (`WidgetPainterTest`, `MorningTextTest`), sin captura.
- Revisión: dos vueltas. Arreglado tras la primera: avisos bajo cero y etiquetas con cifra («en 12 horas: 60 mm») no llegaban a la IA (bloqueante); signo tras «/», «« », «:» y espacio duro; lista de sitios rota bloqueaba guardar para siempre; sin digest se bajaba el APK antes de fallar; null de lluvia contaba como 0 mm. Tras la segunda (LISTO): tramos de horas «12:00-14 h» se leían como −14.

## Pendiente
- Del usuario: visto bueno a una decisión que toca «No se toca» (abajo, la de `saved_places.json.roto`). Si dice que sí, añadirlo a la lista de datos guardados de `CLAUDE.md`; si dice que no, se vuelve a bloquear el guardado y basta quitar `setAside`.
- En el móvil real: que el widget pase a la píldora gris sin red con ColorOS (el repintado de cada 30 min solo se da por bueno allí).
- Para más adelante: sin digest, Ajustes dice «El fichero bajado no es el que tenía que ser» aunque no se ha bajado nada, y «Volver a intentarlo» repite el error (texto de `UpdateSection.kt`, de pantallas); el redondeo de la costa en `AemetClient.kt:174`, solo anotado.

## Decisiones tomadas por el camino
- Umbral del dato viejo: 90 min (tres refrescos perdidos). El aviso de AEMET gana a la píldora gris.
- Lista de sitios rota (JSON que no se entiende): se aparta como `saved_places.json.roto` (solo la última) y se sigue con la lista vacía, en vez de bloquear para siempre sin decir nada; un fallo del disco sí bloquea. `PRIVACY.md` lo recoge.
- Guardar con la lista ilegible no avisa en pantalla (resultado `Unavailable`, silencioso): un cambio de una línea en `MainViewModel`, para no pisar a la parte A.
- Un null de lluvia quita la hora o el día entero: con `forecast_days=10` puede verse un día menos.

## Quién hizo qué
| Bloque | Quién | Modelo |
|---|---|---|
| B1 widget y notificación | construcción | Opus |
| B2 datos y red | construcción | Opus |
| B3 IA y actualizador | construcción | Opus |
| Revisión (2 vueltas) | revisor | Opus |

Reparto por modelo (de `consumo.py`, 2 días, las dos partes): Opus 76 %, subagentes Opus 23 %, Sonnet 1 % · Uso semanal: 84 % → 89 %
