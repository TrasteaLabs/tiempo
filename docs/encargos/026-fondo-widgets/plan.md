# 026 · Fondo de los widgets: color por escena

Aprobado: 30-11-2026 · Uso semanal al empezar: 25 %

## Qué se quiere y por qué
Álvaro ve los widgets mal en su móvil: «hay escenas que no se ven bien, como la de niebla». En su captura (Córdoba, niebla, 4×2 en el OPPO) el widget es un bloque gris violáceo apagado con una franja más clara a media altura que parece una raya. En la hoja de contactos del 025 (`app/build/widget-sheet/despues/4x2_OPPO_328x146.png`) pasa en casi todas: niebla, nublado, lluvia, tormenta, nieve y aviso acaban en el mismo gris azulado, y el sol y los 41° llevan la misma franja. No se distingue qué tiempo hace por el fondo, y la escena se ve sucia.

La causa: el widget pinta la foto del cielo (`SkyPhoto`, las 14 fotos del 009) y encima un velo de tinta `rgb(10,16,40)` medido (`WidgetVeil.kt`) para que el texto blanco llegue a 5:1. Cuanto más clara es la foto, más fuerte es el velo, y las fotos claras (niebla, nubes, nieve) quedan grises y todas iguales. Las dos capas del velo (arriba y abajo) se funden a media altura y dejan ver la foto en una banda: la raya.

Decidido con Álvaro (30-11-2026):
- **Sin foto: un fondo de color diseñado por escena** (degradado propio), que siempre se lee y en el que cada tiempo se distingue del resto. Las fotos se quedan en la app; solo cambia el widget.
- **Texto oscuro en las escenas claras** (niebla, nieve, nublado de día…): la niebla tiene que parecer niebla, fondo claro y letra oscura. El resto, letra blanca.
- **Solo el tiempo, no la hora**: un fondo por tipo de tiempo, igual de día que de noche, salvo el **despejado de noche**, que tiene el suyo (con la luna que ya se pinta). Sin hora dorada en el widget.

## Qué no entra
- La app (pantalla principal, Ajustes, ventana del día): sigue con sus fotos y su velo.
- El contenido y la composición de cada tamaño (lo del 025 se queda: textos, horas, días, píldoras, umbrales de tamaño). Solo cambian el fondo y el color de lo que va encima.
- Elegir el sitio de cada widget (pasa a ser el 027) y Play Store (028).
- Animaciones o fondos que se mueven.

## Cómo se hace
Hoy, en `app/src/main/java/com/trastealabs/tiempo/widget/`:
- `WidgetFrame.kt` elige `photo = widgetPhoto(state, now)` (un `SkyPhoto` con día/dorada/noche).
- `WidgetPainter.kt` (`paintWidget`) decodifica una banda de la foto (`bandDecoder` → `decodeBand`), mide el velo con `solveVeil` y lo pinta (`drawVeil`); la píldora de «Abre la app» usa `solvePill`. Texto, iconos y píldoras van en blanco o sobre tinta `VEIL_*`. La luna se pinta en el despejado de noche.
- `WidgetVeil.kt`: el velo medido. Tests: `WidgetVeilTest`, y en `WidgetPainterTest` el contraste ≥ 4,5 sobre las 14 fotos y la memoria.
- La escena de la app: `domain/Scene.kt` (`sceneOf(sky, isDay, shownC)`, con el sol por escalones de temperatura) y `domain/Sky.kt` (`CLEAR, PARTLY_CLOUDY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, STORM`).

Lo nuevo:
- **Fondo del widget como dato, no como foto.** Un tipo propio del widget (p. ej. `WidgetBackdrop`) que sale del cielo actual, de si es de día y de la temperatura que se ve: uno por tipo de tiempo (despejado —con sus tonos por temperatura, los mismos escalones que la app: frío, templado, calor, calor fuerte—, poco nuboso, nublado, niebla, llovizna/lluvia, tormenta, nieve) más el despejado de noche. De noche, cualquier otro tiempo usa su fondo de siempre. Cada fondo dice sus colores (degradado y, si hace falta, un brillo suave para dar profundidad; nada de ruido ni texturas de foto) y su **tinta**: clara (texto blanco) u oscura (texto oscuro). La regla vive en una función pura, testeable sin Android.
- **El pintor pinta el degradado** en lugar de la foto y deja de usar `bandDecoder`, `solveVeil` y `drawVeil` en el widget. El velo medido deja de hacer falta: el contraste lo garantiza el diseño de cada fondo y lo fija un test. `WidgetVeil.kt` se retira si nada más lo usa (la píldora de «Abre la app» pasa a colores fijos por tinta); se quitan sus tests y lo que lo nombre (inventariar con `grep` código, tests, comentarios, `DESIGN.md`).
- **Todo lo de encima sigue a la tinta**: textos y sus opacidades (principal, secundario como «Máx · Mín», horas), iconos del tiempo (`ic_wx_*`, hoy tintados de blanco), la luna, la píldora «Sin conexión», la de «Abre la app» y la del sitio. Las píldoras de aviso (amarillo, naranja, rojo) se quedan con sus colores, pero se comprueba su contraste y su borde sobre fondos claros.
- **Diseño de la paleta** (Opus, con `DESIGN.md` y el manual Cristal delante): colores que se reconozcan (la niebla gris perla y suave, la tormenta oscura y violácea, la lluvia azul pizarra, la nieve blanca fría, el sol azul limpio que se calienta hacia ámbar con la temperatura, la noche azul tinta), coherentes con la app y sin que dos escenas se confundan. Se elige mirando la hoja de contactos, no a ojo en el código.
- La tarjeta del widget lleva las esquinas y el marco de hoy.

Alternativas descartadas con Álvaro: dejar las fotos con otro tratamiento (las claras seguirían pareciéndose) y foto suave como textura bajo el color.

## Bloques
Construcción: Opus, esfuerzo alto (toca el widget, retira el velo medido y cambia tests existentes). Una sesión.

1. **Paleta y regla del fondo** · normal · Hoja de contactos «antes» (`WidgetSheetTest` con `-PwidgetSheet=antes`). La función que da el fondo de cada situación, la paleta con su tinta, y una hoja de solo fondos (todos, con texto de muestra encima en sus opacidades) para elegir y afinar los colores. Tests de la regla.
2. **Pintor con fondo de color** · normal · `paintWidget` pinta el degradado; texto, iconos, luna y píldoras siguen a la tinta; se retira el velo medido y la decodificación de la foto en el widget. Todos los tamaños (2×1 a 4×4) y estados (sin datos, dato viejo, sin conexión, aviso, frase de IA). Hoja «después» y `critique` de Impeccable sobre ella.
3. **Recorrido en el emulador** · normal · Widgets puestos en `PersonalOS` con «Tiempo dev» y `DemoReceiver`: cada escena en cada tamaño, sobre fondo de escritorio claro y oscuro; TalkBack igual que antes.
4. **Vistas previas y papeles** · rutinario · Regenerar `widget_preview_*.webp` (`WidgetPreviewTest` con `-PwidgetPreviews=1`), actualizar `DESIGN.md` (sección Widget y la línea de la cabecera sobre el velo), `CLAUDE.md` si algo de lo que dice cambia, `ESTADO.md`.

## Cómo se comprueba
- `check` en verde.
- Tests nuevos o cambiados: la regla del fondo (cada cielo de día y de noche; despejado por escalones de temperatura en sus límites; noche despejada frente a noche con otro tiempo; sin datos); contraste ≥ 4,5 (objetivo 5, como hoy) de cada rol de texto, con su opacidad, en el peor punto de cada fondo y con su tinta; contraste de las píldoras (sin conexión, abre la app, avisos) sobre cada fondo; que el widget ya no decodifica fotos; `WidgetMatchesAppTest` y `widgetDescription` sin cambios de contenido.
- Hojas de contactos antes y después, reducidas, en `docs/encargos/026-fondo-widgets/capturas/` (4×2 y 4×1, todas las escenas).
- En el emulador: lo del bloque 3.

## Ayudas externas
Impeccable (`critique`) sobre la hoja «después», obedeciendo a `DESIGN.md`. `android-skills:glance-appwidget-updates-and-memory` como referencia si se toca la memoria del bitmap. Ninguna más.

## Trampas
- Texto oscuro con opacidad baja se pierde antes que el blanco: medir el secundario y las horas, no solo la temperatura.
- Los iconos `ic_wx_*` se tintan hoy de blanco en el pintor: buscar todos los sitios donde se fija el color (también la nube tachada y el triángulo del aviso).
- La luna lleva alfa pensado sobre foto oscura: revisar que en el despejado de noche no quede un disco gris.
- Retirar el velo del widget no toca el de la app (`Glass.kt`, `TextBackdrops.kt` y los generados por `tools/`), que es otra cosa.
- El fondo de escritorio asoma por las esquinas redondeadas: probar sobre fondo claro y oscuro.
- `versionName` sigue en 1.1.0 (no hay estable 1.1.0 publicada): no se sube.

## Del usuario
- Nada antes de empezar.
- Después de la entrega, con la beta que publique GitHub: mirar los widgets de la cuarta página del OPPO unos días, con el tiempo que haga, y decir qué escena no le convence.
