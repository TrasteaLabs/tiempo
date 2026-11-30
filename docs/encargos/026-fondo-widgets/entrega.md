# 026 · Entrega

30-11-2026 · en `main` (ae4a820) · vuelta atrás: etiqueta `antes-026`

## Qué hace ahora
Los widgets ya no llevan la foto del cielo con el velo oscuro encima. Cada tipo de tiempo tiene su propio fondo de color: niebla en gris perla, nublado en gris plata, nieve en blanco frío, lluvia en azul pizarra, tormenta en violeta oscuro, poco nuboso en azul agrisado y despejado en azul, que pasa a ámbar con el calor. El despejado de noche es azul tinta y lleva la luna. Sobre niebla, nublado y nieve el texto va oscuro, y en el resto, blanco. Se acabaron el gris igual para todo y la raya a media altura. La app no cambia.

## Cómo verlo
1. Instala la beta que publique GitHub y mira los widgets de la cuarta página del OPPO con el tiempo que haga.
2. Con la versión dev: `adb shell am broadcast -a com.trastealabs.tiempo.debug.DEMO -n com.trastealabs.tiempo.dev/com.trastealabs.tiempo.demo.DemoReceiver --es scene FOG` (y `SUN_COOL`, `SUN_MILD`, `SUN_HOT`, `SUN_SCORCHING`, `CLOUDS`, `RAIN`, `STORM`, `SNOW`, `NIGHT_CLEAR`, `NIGHT_RAIN`).

Capturas: `capturas/4x2-antes.jpg` y `capturas/4x2-despues.jpg`, `capturas/4x1-antes.jpg` y `capturas/4x1-despues.jpg`, `capturas/fondos.jpg` (la paleta) y `capturas/emulador-escenas.jpg` (el escritorio del emulador, escena a escena).

## Comprobado
- `check`: `BUILD SUCCESSFUL in 2m 29s`, unos 1640 tests. En una de las pasadas falló `PlacesScreenTest` por carga, no por este encargo: solo pasó en verde, y la pasada completa siguiente también.
- Tests nuevos:
  - La regla del fondo: cada cielo de día y de noche, los escalones del despejado en sus límites (19,49/19,5…37,5) y el caso sin datos.
  - El contraste de cada rol de texto, con su opacidad, en el peor punto de cada fondo: ≥ 4,5, y el principal ≥ 5. También medido en los píxeles pintados de los cuatro tamaños, con aviso, sin conexión y con la frase de la IA.
  - La píldora de los avisos (borde incluido) frente al fondo, a ≥ 3.
  - En los fondos claros no se pinta nada blanco.
  - El fondo pintado coincide con su fórmula.
  - El widget ya no nombra fotos ni velo.
  - El widget casa con la foto de la app: el mismo cielo, la misma noche y el mismo escalón de temperatura.
- En el emulador (PersonalOS, «Tiempo dev», widgets del 4×3 y 4×1): las 11 escenas de la demo, la niebla con aviso amarillo, la nieve sin conexión y la descripción de TalkBack, igual que antes.
- Impeccable, crítica sobre la hoja «después»: nublado y nieve eran el par que más se parecía, así que la nieve pasó a ser más fría y azulada. Lo demás se dejó como estaba: el borde blanco del aviso rojo sobre fondos oscuros es el que pide la medida, y la jerarquía del texto sale del tamaño y del peso, como en la app.
- Revisión: LISTO, sin bloqueantes. Se arreglaron estas tres cosas:
  - En las noches de nublado, niebla o nieve se reservaba el hueco de la luna aunque no se pintara. Ahora la luna no va en el frame.
  - La vista de antes de que Glance pinte (`widget_preview.xml`) seguía azul con letra blanca. Ahora tiene el fondo y la tinta nuevos.
  - Faltaba un test de que el borde de los avisos se pinta de verdad.

## Pendiente
- Del usuario: durante unos días, con la beta, mirar los widgets del OPPO con el tiempo que haga y decir qué escena no le convence.
- En el móvil real: cómo se ven los colores en la pantalla del OPPO, las esquinas sobre su fondo de escritorio y el 2×1, que no estaba puesto en el emulador (sí está en la hoja de contactos).
- Para más adelante: ningún test del widget pasa por la salida y la puesta del sol reales (los datos de prueba no las traen y la regla tira de `isDay`). La regla de noche es la misma función que usa la app.

## Decisiones tomadas por el camino
- Tinta clara: el principal al 100 % y el secundario al 88 %. Tinta oscura (`#151C2B`): el principal al 100 % y el secundario al 74 %. Antes eran el 92 % y el 75 % sobre la foto: con fondos de color hacía falta otro reparto para llegar a 4,5 en el peor punto.
- Sin datos, el fondo es el del nublado, con «Abre la app» en su píldora.
- La luna solo va en fondos de tinta clara: en la niebla, el nublado o la nieve de noche sería un disco gris. La de noche con lluvia, tormenta o poco nuboso se queda.
- Los avisos llevan un borde de 1 dp solo cuando su color no llega a 3:1 con algún punto del fondo: el amarillo en los fondos claros y el rojo en los oscuros y en el ámbar. Va oscuro en los fondos claros y blanco en los oscuros.
- La hora dorada no existe en el widget: al amanecer y al atardecer se ve el despejado de día, como pide el plan.

## Quién hizo qué
| Bloque | Quién | Modelo |
|---|---|---|
| 1 Paleta y regla | construcción | Opus |
| 2 Pintor | construcción | Opus |
| 3 Emulador | construcción | Opus |
| 4 Vistas previas y papeles | construcción (vistas previas, capturas) y rutinario (DESIGN.md, comentarios) | Opus, Sonnet |
| Revisión | revisor | Opus |

Reparto por modelo (de `consumo.py`, últimos 2 días del proyecto): opus 80 %, sub-opus 14 %, sub-sonnet 3 %, fable 2 %, sub-haiku 1 % · Uso semanal: 25 % → 26 %

## Para la casa
- Un `val` de nivel superior que apunta a un enum, en el mismo fichero que las funciones que usa ese enum para iniciarse, sale `null` según quién se cargue primero (pasó con `LOADING_BACKDROP`). Arreglo: `get()` o `const`.
