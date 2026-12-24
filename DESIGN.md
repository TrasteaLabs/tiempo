# Diseño de El Tiempo

Cristal aplicado a esta app. El manual completo es `estilo/cristal.md` del plugin Becario (versión 1.6; lo nuevo de la 1.6, el movimiento de las webs, no toca Android); aquí va solo lo que decide cómo se ve y se mueve **esta** app. Lo leen la construcción y, si se usa, Impeccable (este fichero manda sobre su gusto). La referencia es la app en marcha, no las maquetas antiguas.

## Naturaleza
- Qué es: app del tiempo para Android, probada sobre todo en ColorOS (OPPO Find X8 Pro); se mira varias veces al día, de un vistazo, y sobre todo en el widget.
- Escena: el cielo según la hora y el tiempo, con 14 fotos (009) elegidas por `ui/scene/` y la luna real. Quieta: solo cambia con el dato, con fundido. En Ajustes y Sitios, la misma foto desenfocada y velada (`SecondaryBackdrop.kt`).
- Color: azul de cielo y ámbar (`OnSky.Temperature` `#FFD27A`); lluvia en azul claro en las barras (`OnSky.Rain`); sus cifras, en blanco sobre la escena (019). La interfaz es blanca con opacidad sobre la escena; sin color dinámico de Android.
- Protagonista: la temperatura de ahora (112 sp, `AppFigures.mainTemp`) con su referencia («2° más que ayer»). Momento especial: el astro sube detrás del panel y la temperatura viaja desde la última vista (`TravelingNumber.kt`).

## Letra, material y forma
- Google Sans Flex en cinco pesos; la escala de M3 en `ui/theme/Type.kt` (`CristalType`) más las cifras propias de `AppFigures`. Etiquetas de datos a 12 sp como mínimo; 11 (`labelSmall`) solo en ejes.
- Niveles de texto (019), medidos con `tools/medir_niveles.py` a **4,5:1 sobre el punto más claro** de las 14 fotos con su velo y vigilados por `TextLevelsTest` (ningún alfa de texto escrito a mano fuera de `Type.kt`):
  - Cabecera de la principal y franja del día, sin tarjeta (`OnSky`): todo al **100 %**; la jerarquía sale del tamaño y el peso.
  - Dentro de las tarjetas de la principal (`OnCard`, 030): cifras y **frases siempre al 100 %**, y un secundario al **80 %** solo para horas, mínimas, mm, % y detalles de las fichas. Cabe porque el velo de las tarjetas subió unos 10 puntos.
  - La sombra del texto (`SceneShadow`) solo la llevan la cabecera y los mensajes, que van sobre la foto sin tarjeta (030).
  - Ajustes y Sitios (`OnScreen`): principal 100 %, secundario, terciario y ayuda de los campos al **85 %** (el peor punto, una postal, pide 0,81).
  - Hojas, ventana del día y diálogo (`OnSheet`): principal 100 %, secundario **78 %**, terciario y ayuda **62 %** (5,4:1 sobre el panel más claro de la hoja).
  - Lo atenuado (horas pasadas, modelos que se apartan, «nada» del polen) apaga el dibujo (barras, línea, iconos, fondo), no el texto.
  - Texto de color sobre la escena: no llega (el azul claro de la lluvia daba 3,6:1 en las tarjetas de día). Las cifras de lluvia van en blanco y el azul lo llevan las barras.
  - La franja de la foto del día lleva un oscurecido extra por foto (`DAY_BAND_SHADE`) en las nueve de día que no llegaban ni con el texto al 100 %. Desde el 030 vale desde el borde de arriba, donde va la fecha.
- Tintas de día (030, `scene/SkyInk.kt`), una por foto y la misma en las tarjetas, el velo de la cabecera y el fondo de Ajustes y Sitios: **pizarra** `#0A1C58` para todo lo de día, **añil** `#1A1648` para las dos doradas y **ciruela** `#341240` solo para el calor fuerte. Noche y tormenta siguen con su cristal de noche `#0A1028`. La fuerza la mide `tools/build_skies.py` y va del 60 al 76 % según la foto y la zona.
- El fondo de Ajustes y Sitios sale del 62 % de arriba de la foto (cielo, nunca la arena), más desenfocado y con la saturación a 1,35.
- Barras (030): el contenido pasa por detrás de la de estado y la de gestos, y sus huecos van dentro del desplazamiento. Arriba, con la pantalla desplazada, un velo quieto de la tinta del 55 al 0 % (`StatusVeil`); abajo, nada. El cristal de las barras nace en el canto de la pantalla y solo tiene borde por abajo (1 dp, blanco al 20 %).
- Nada encima de una letra (030): estrellas y copos dejan libre el sitio de la cabecera, y las estrellas se apagan al desplazar. Las tarjetas no llevan gotas: a un tamaño que no estorbe parecían motas, y la lluvia ya la cuenta la escena.
- Cristal (desenfoque) solo en la barra superior de Ajustes y Sitios y en la barra plegada de la principal (030), todo en `glass/GlassTopBar.kt`. Con ahorro de batería, esas barras son opacas (`CristalColors.SheetSurface`). Tarjetas, chips y campos: `Modifier.translucent` sin desenfoque, con el tono de cada foto (`GlassTone.forPhoto`). Hojas, ventana del día y diálogos: opacos (`CristalColors.SheetSurface`).
- Radios y espaciado de Cristal: tarjetas 28 (resumen, 24 horas, días, postales), fichas 22, piezas de dentro 18 o menos; pasos de 4 y margen lateral 16 en la principal, Ajustes y Sitios (024). Dentro de una tarjeta el texto empieza también a 16 (a 32 del canto), 12 entre tarjetas y 24 de la cabecera al resumen. En las hojas y la ventana del día, margen 12 con tarjetas de 28 (030). Zona táctil de 48 dp en todo lo pulsable.
- Iconos de la barra de estado y de navegación siempre claros (`enableSceneEdgeToEdge`, 024): todo fondo de la app es oscuro (el del widget no cuenta).
- Cabecera de la principal (030): de arriba abajo, el sitio, la fecha, la cifra, el cielo en 22, «Máx · Mín» en 16 (con «Sensación» solo si difiere 2° o más) y un renglón de 14 con lo que cambia desde ayer y su flecha. Sin píldoras. La fiabilidad sale en ese renglón solo si es media («Previsión menos segura») o baja («Previsión poco segura»). La luna ocupa el hueco entre el nombre y el grado, a la derecha, y el sol no lleva reflejos de lente.
- Ajustes (030, decidido por Álvaro) es un engranaje de 24 dp sin círculo, arriba a la derecha, a 16 dp del canto; con versión nueva lleva un punto blanco y abre directo «Versión de la app». Cuando la cifra sale por arriba entra la barra plegada de 52 dp, con el sitio (abre Sitios), el icono y los grados (vuelve arriba) y el engranaje. En los mensajes sin datos, Ajustes sigue debajo del mensaje.
- Pie de la principal: una línea corta, sin cápsula ni subrayado (030), que es entera el enlace a Open-Meteo, sobre un velo del tono con que acaban las tarjetas (suelta sobre la arena daba 1,6:1); los créditos completos, en Acerca de (024).
- Widget: bitmap pintado por `widget/WidgetPainter.kt` sobre un fondo de color por escena (`WidgetBackdrop.kt`, sin foto ni velo) con tinta clara u oscura y contraste medido (≥ 4,5:1 en el peor punto). Ver «Widget» en Componentes y estados.

## Movimiento
- El de Material 3 (`MotionScheme.standard()`), sin rebotes. Firma: el astro que sube y la cifra que viaja.
- Pasar de pantalla: hoy con el sistema propio de `ui/motion/ScreenHost.kt`. **Pendiente:** cambiarlo por Navigation 3 (planificado en `ESTADO.md`); hasta entonces no se toca.
- Con «Quitar animaciones» o ahorro de batería (`SkyClock.allowed`): fundidos de 150 ms, sin reloj de cielo, sin intro y sin cuenta de temperatura.

## Componentes y estados
- Principal: cabecera con la cifra, barra plegada, resumen (IA o `Summary.kt`), horas (`HourlyChart.kt`), días (`DailyList.kt`), aire y polen, avisos. Ventana del día como hoja. Pregunta a la IA en su hoja.
- **La frase da la conclusión, la gráfica o la fila da la cifra, y ninguna repite a la otra en la misma pantalla** (030). Por eso el Resumen no dice % ni mm.
- Resumen (030): la primera frase contesta a hoy y a lo que viene, y hace de título en 16 SemiBold con el cielo de ahora delante («Sin lluvia hasta el viernes» y debajo, en 14, «Hoy, hasta 26° hacia las 16:00»). Con lluvia hoy manda la lluvia; con 35° o más, el calor; desde las 20:00, la noche. El rótulo «Resumen» queda solo para TalkBack. El parte de la IA va en 16 con su «IA · 13:20» debajo.
- Horas (030): tres alturas de gráfica según haya que contar, 194 con barras de lluvia, 152 solo con % y 136 en seco. La unidad («lluvia en mm», «sin lluvia») va una vez, en la fila del título, y en cada celda solo la cifra. El ancho de la columna deja siempre asomar media por la derecha, que es lo que dice que se desliza. El relleno de la línea va de canto a canto.
- Días (030): «Jue 24», filas de 48, sin rayas entre ellas y sin el anillo de fiabilidad por fila del 003. En su lugar una sola marca, «Desde el lunes, menos seguro», donde baja la confianza (`lessSureFrom`). La lluvia, «85 % · 9,6» junto al icono; si con la letra grande la barra se queda en menos de 44 dp, en un segundo renglón. TalkBack lee cada fila como una frase entera.
- Ventana del día (030): la franja de la foto cuenta el día una vez y ya no hay tarjeta de resumen. Arriba, la fecha y el sitio, y a la derecha el icono del cielo en 36 sin texto; abajo, la máxima en `displayLarge` y la mínima en `headlineSmall` sobre la misma línea, y la frase del día a todo el ancho en `bodyLarge`, con el cielo delante solo si ella no lo dice («Despejado. Sin lluvia, hasta 26° hacia las 16:00»). Mide 196 como poco y crece con el texto. La tira de días va de canto a canto. Otro día se abre por las 08, o una hora antes de que llueva.
- Modelos (030, sustituye al marcador y las fichas del 004): una frase que dice si coinciden y una fila de 36 por modelo con su máxima como un punto de 8, del color de su temperatura, en una escala común de 8° como poco. La raya vertical es la previsión que se ve en la app. El que se aparta va apagado, sin leyenda; los mm, solo si alguno los da.
- Letra grande (030): en las hojas de viento, humedad y avisos, desde el 115 % la etiqueta va encima de su valor (`stacksLabels`); en «Modelos», la pista baja a su propia línea cuando no le quedan 64 dp; desde el 160 %, viento y humedad van uno debajo del otro (`stacksColumns`).
- Avisos (030): el más grave, en franja entera de su color y con el título en 16; hace de titular y las frases van todas en 14. Los demás, en filas de 48 dp con el icono del fenómeno en un disco de su color. La zona se dice una vez si es la misma.
- Estados: sin datos, sin permiso, sin conexión (píldora) y aviso de AEMET, en `MessageScreen.kt` o banners.
- Esperas (020), con esqueleto del tamaño de lo que viene y nunca «Cargando…»: la principal (`MainSkeleton.kt`: sitio, cifra, resumen con la frase de qué se hace, 24 horas y 10 días; leyendo lo guardado solo sale pasados 400 ms), la búsqueda de sitios (`PlaceSearchUi.kt`) y la pregunta a la IA (`AskSheet.kt`: indicador, frase y tres barras del tamaño de la respuesta).
- Piezas de M3 en lo que se elige (020): el proveedor de IA es un `SegmentedButton`; la tira de días de la ventana del día, `Tab`. Lo blanco lleva la tinta `onPrimary` del tema (`WhiteInk`) y el interruptor, `cristalSwitchColors()` (`ui/theme/Controls.kt`); `D24GuardTest` vigila que no vuelvan a mano.
- Botones con verbo: el diálogo de la hora dice «Dejar como está» y «Poner hora».
- Lector de pantalla: cada bloque se lee como una frase; la cifra que viaja se anuncia una sola vez con su valor final y su referencia.

### Widget (025, 026)
- Fondo (026): de color, diseñado por escena (degradado diagonal con un brillo suave), uno por tipo de tiempo e igual de día que de noche; el despejado va por escalones de temperatura (fresco, templado, caluroso, achicharrante) y solo el despejado de noche es distinto. Sin hora dorada. Cada fondo trae su tinta (`WidgetInk`): clara (texto blanco; principal 100 %, secundario 88 %) u oscura (principal 100 %, secundario 74 %) en nublado, niebla y nieve. Sin datos, el de nublado. Textos, iconos y píldoras siguen a la tinta; «Sin conexión» y «Abre la app» llevan píldora fija por tinta, y las de aviso conservan su color con borde de 1 dp si no llegan a 3:1 con el fondo. La luna solo se pinta en fondos de tinta clara. Contraste vigilado por `WidgetBackdropTest` y `WidgetPainterTest`.
- Cuatro versiones según el tamaño (dp): pequeña si el ancho es menor de 200 (2×1 y 2×2); mediana si el alto es menor de 130 (3×1, 4×1); grande de 130 a menos de 190 de alto (4×2, 3×2); alta desde 190 de alto (4×3 y más): la grande más una fila de próximos días (hasta 7, desde mañana: día corto, icono, % de lluvia desde 20 %, máxima y mínima en la misma línea, la mínima más apagada).
- Selector, tres entradas: «Tiempo» (nace 4×1), «Tiempo (grande)» (4×2) y «Tiempo (próximos días)» (4×3). Cada una con su vista previa pintada por el mismo pintor con datos de la demo (`WidgetPreviewTest` con `-PwidgetPreviews=1`; `res/drawable-nodpi/widget_preview_*.webp`). `minWidth` de 250 dp porque el launcher de Pixel nace con `minWidth` e ignora `targetCellWidth`; se puede bajar a 2×1.
- Mismas cifras y formas que la app: «Máx 26° · Mín 12°» (la máxima nunca por debajo de la cifra de ahora), hora del dato como «10:20», «ayer 08:20» o «7/6 09:00», aviso con el fenómeno entero y en mayúscula («Temperaturas máximas»); en 4×2 y días, «Tormentas · hasta las 21:00» si acaba hoy y cabe.
- Lluvia: una línea corta en todos los tamaños («Lluvia a las 16:00», «Lluvia hasta las 13:00», «Lluvia todo el día», «Nieve…»), con la misma regla que la app (desde 0,2 mm en 24 h). Va en lugar de la palabra del cielo y gana a la frase de la IA. En la fila de horas del 4×2 y de días, el % junto al icono desde 20 %. Sin celda «Ahora»: las horas empiezan en la siguiente.
- Dato viejo (sin conexión o de más de 90 min): píldora «Sin conexión · 08:20» (o solo la hora si no cabe) en la esquina. Con aviso a la vez, la nube tachada y la hora van detrás del nombre (o en su lugar en el 4×1 si no cabe) y el aviso sigue en su píldora. Nunca un dato viejo sin decirlo.
- 2×1: icono y temperatura; debajo una línea por prioridad: aviso (con nube y hora si además es viejo), sin conexión, lluvia, «Máx · Mín». Sin nombre del sitio.
- 4×1 y 3×1: una hora por debajo de 260 dp de ancho, dos hasta 300 y tres desde 300; celdas de 40 dp. La luna solo si caben antes el nombre, la hora del dato y el aviso.
- Ningún texto se recorta a medias en cifras: el máx · mín va entero o no va; la lluvia pierde «las» antes que la hora.
- Tocar el widget abre la app en «donde estoy», también si estaba abierta en un sitio guardado.

## Lo que no hacemos
- Cristal sobre lo que se mueve (`D24GuardTest`), cristal sobre cristal, escena en movimiento continuo.
- Rojo para algo que no sea un aviso. Solo color para decir algo (lluvia, nivel de aire): siempre va con cifra o palabra.
- Filas de valores vacíos repetidos («0 %» hora tras hora): las horas enseñan la probabilidad solo desde el 20 % (`hourRainRow`) y, si no llega ninguna, la gráfica es más baja y «sin lluvia» va en la fila del título.
- Pantalla de bienvenida con el parte en grande: descartada.

## Excepciones aceptadas
- Tema solo oscuro: la escena siempre se vela, no hay versión clara de la app. El widget es la excepción: sus fondos de nublado, niebla y nieve son claros, con tinta oscura.
- Sin dinero en la app: la regla de importes de D25 no aplica (el gasto de IA se cuenta en llamadas y tokens).
- Foco con teclado (D25 §12): no aplica en el móvil; los campos de texto sí cuidan la acción del teclado.
- El widget es un bitmap: su texto no sigue la letra grande del sistema. TalkBack lee una descripción del widget entero: sitio, temperatura, cielo, máx y mín; lluvia o frase; las horas que se ven («Próximas horas: 11:00, 10° y 20 % de lluvia; …»); los días que se ven; el aviso; y la edad («Sin conexión, datos de las 08:15» si es viejo, aunque haya aviso).
- Cifras fuera de la escala de letra (`AppFigures` en `ui/theme/Type.kt`, decidido el 10/11): la temperatura de ahora a 112 sp y la de «donde estoy» en Sitios a 68, las dos en Light. Es la decisión 9 de Cristal: aquí la cifra es la pantalla.
- Cómo se escriben los grados (030): en la app, signo menos de verdad («−12°», `degreesText`), nunca un guion. En la cabecera el «°» cuelga fuera y lo que se centra son las cifras. De 36 sp en adelante las cifras van algo más juntas (−0,02 em; la de 112, −0,03). Las cifras de ancho fijo son solo para las columnas y para la que viaja mientras cuenta.
- Colores de nivel (`ui/AirPollenTiles.kt`), siempre con la palabra del nivel al lado, nunca solos. Aire, escala europea aclarada para el cristal: buena `#6EE7DC`, razonablemente buena `#7FD9A8`, regular `#F2E36A`, desfavorable `#FF7B6E`, muy desfavorable `#E8577F`, extremadamente desfavorable `#B98AF0`. Polen: bajo `#8FDDA0`, moderado `#F5D36B`, alto `#FF8A6B`; «nada» va apagado, sin color.

## Tests de diseño (Cristal §14)
- Voz: `VoiceTest` (nada de «Cargando…», «¡Ups!», «¿Estás seguro?», «pronto» ni el «nosotros» de empresa en `strings.xml`).
- Contraste: `TextLevelsTest`. Lo prohibido: `D24GuardTest`. Zona táctil de 48 dp: en los tests de cada pantalla (`assertTouchAtLeast48`).
