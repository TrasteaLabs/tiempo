# 024 · Revisión completa

Aprobado: 2026-11-29 · Uso semanal al empezar: 84 % (límite de 5 h al 44 %)

## Qué se quiere y por qué
Álvaro ha pedido una revisión entera de la app: fallos, incoherencias, cosas que se ven mal y cosas que no tienen sentido. Lo que más le molesta es lo que **parece tocable y no hace nada**. En sus palabras: «parecen como cosas que puedes tocar, pero realmente no hacen nada cuando las tocas». Sus ejemplos: la caja de «Próximas 24 horas», la del sol y, dentro del día, viento y humedad. También quiere **remodelar por completo Ajustes**: hoy empieza con el consumo de Open-Meteo en cifras enormes, que «parece el encabezado y ocupa mucho».

La revisión ya se hizo en la conversación del encargo: cuatro revisores de código (principal, ventana del día, Ajustes y Sitios, fondo) y un recorrido con capturas en el emulador. Lo que encontraron está abajo, en «Hallazgos». Esta construcción **arregla esa lista**, no vuelve a auditar desde cero. Si al arreglar aparece algo del mismo tipo, también entra.

Al terminar debe cumplirse:
- Todo lo que parece botón hace algo.
- Lo que no hace nada deja de parecer un botón.
- Ajustes se entiende de un vistazo.
- El mismo dato se dice igual en todas partes.
- Los fallos de fondo (widget congelado sin red, sitios que se pueden perder, comprobación de la IA) están cerrados con test.

## Qué no entra
- Funciones nuevas que no estén aquí, aunque se le ocurran a quien construye. Tampoco publicar en Play Store ni nada del 023.
- Reordenar los sitios guardados, Navigation 3 ni `targetSdk` 37.
- Quitar funciones. El consumo de Open-Meteo y el registro de refrescos **se mueven**, no se borran. Los créditos completos se quedan en «Acerca de».
- Rediseñar la pantalla principal o la ventana del día. Se arreglan sus piezas; el orden de las tarjetas y la escena no cambian.
- Publicar la estable.

## Decisiones tomadas en la conversación
- **Toques en la principal.**
  - Toda la caja «Próximas 24 horas» abre el día de hoy.
  - Tocar una hora concreta de la gráfica abre **el día de esa hora**: las 03:00 de la madrugada son mañana. Deslizar de lado sigue moviendo las horas.
  - Sol y luna abren el día de hoy.
  - «Resumen» no abre nada: Álvaro dijo que no hace falta.
  - Él habló de «1 hora». En el código no hay tarjeta con ese nombre; se entiende como la columna «Ahora» o cualquier hora de la gráfica, y la regla anterior lo cubre.
- **Toques en el día.** Viento y humedad abren cada uno su hoja hora a hora (`HourlySheet`), **con las horas de ese día**. La píldora de fiabilidad y las fichas de cada modelo **dejan de parecer botones**: menos borde y fondo, sin abrir nada.
- **Señal común.** Toda tarjeta que se toca lleva la misma señal discreta (la › que ya usan los avisos, o la que decida el diseño con Cristal), y las que no se tocan no la llevan.
  - Viento, humedad y aire, cuando no tienen nada que abrir, se pintan sin la señal.
  - La fila «Hora» de la notificación se ve apagada si el interruptor está apagado.
  - La píldora de pregunta con el tope gastado se ve apagada de verdad, no solo el icono.
- **Ajustes nuevo, de arriba abajo:**
  1. **Parte de la mañana**, tal cual, con botón para abrir los ajustes de notificaciones si falta el permiso.
  2. **IA compacta.** Una línea de estado («Claude · …abcd · funciona», o «Sin clave») y «Configurar», que despliega proveedor, clave, «Probar» y «Borrar». Privacidad: **siempre visible una línea** («A la IA van cifras y horas, nunca dónde estás») y el detalle en «Más». La introducción larga, plegada.
  3. **Versión de la app** en una línea («Al día · 1.1.0 · Buscar ahora»), con el interruptor de betas dentro. Si hay versión nueva, sube arriba del todo con sus notas y «Bajar e instalar».
  4. **Widget y refrescos** en una línea («Último refresco 10:15 · bien · peor hueco 41 min»), con «Ver detalles ›».
  5. **Acerca de** en una línea («Tiempo 1.1.0 ›»), que abre su propia pantalla con atribuciones, enlaces, licencias y sello. La versión sale una sola vez.
- **Pantalla nueva «Datos técnicos»**, a la que se llega desde «Widget y refrescos». Lleva el consumo de Open-Meteo (hoy y mes, en dos líneas, sin la cifra de 64 sp), el registro de 24 h y lo de AEMET.
- **Ajustes se abre en cualquier estado**: sin permiso, sin conexión o sin datos. Hoy solo existe con datos (`MainScreen.kt:180`). La entrada sigue abajo del todo; a Álvaro le vale.
- **Pie de la principal:** una línea corta con buen contraste («Datos: Open-Meteo · AEMET», con enlace de 48 dp). Los créditos enteros van a «Acerca de». Las condiciones de Open-Meteo (CC BY) se cumplen con la atribución visible y a un toque.

## Cómo se hace
Así está hoy: pantallas en `app/src/main/java/com/trastealabs/tiempo/ui/` (principal: `MainScreen.kt`, `WeatherCards.kt`, `AirPollenTiles.kt`, `HourlyChart.kt`, `DailyList.kt`; día: `ui/day/`; Ajustes: `SettingsScreen.kt` con `AiSection.kt`, `MorningSection.kt` y `UpdateSection.kt`; pantallas que se apilan: `motion/ScreenHost.kt`). Las reglas de texto están en `domain/Summary.kt`, `Cards.kt`, `DayDetail.kt`, `Next24Rows.kt` y `Format.kt`. El fondo, en `refresh/`, `widget/`, `data/` y `update/`.

- **Hojas del día.** `windRows` y `humidityRows` (`Next24Rows.kt:68-88`) hoy empiezan en `now` y llaman «Ahora» a la primera fila. Tienen que aceptar un inicio y un fin (el día elegido) y poner «Ahora» solo si la hora en curso está dentro. La hoja se abre igual que desde la principal.
- **Gráfica de 24 h.** El toque y el deslizamiento conviven: un `clickable` en la tarjeta y la detección del toque por columna en la gráfica (`HourlyChart.kt`). Abre la ventana del día con la fecha local de esa hora, en la zona de Open-Meteo.
- **Datos técnicos y Acerca de** son pantallas nuevas en `ScreenHost`, como Ajustes y Sitios, con `GlassTopBar` y con atrás predictivo. No llevan cristal en lo que se mueve (`D24GuardTest`).
- **Una sola fuente por dato.** El porcentaje se escribe siempre «40 %»: un solo formateador en `Type.kt`/`Format.kt` que usa todo. Lo mismo para las horas (siempre «07:30») y la fecha.
- **Versión:** sube `versionName` a **1.1.0** (es un encargo y la 1.0.0 está publicada). Solo la parte A toca `version.properties`.
- `DESIGN.md` se corrige donde diga cosas que ya no son: la cifra de 64 sp, márgenes de 12 frente a 16 y radios. Se elige un valor y se aplica igual en las tarjetas hermanas.

## Bloques
Construcción: Opus, esfuerzo **alto** (arreglos en código existente y muchos casos límite). **Dos partes independientes, a la vez**: A (pantallas) y B (fondo). Cada una en su propio worktree de ruta corta: `C:/Users/alvar/wa-024a` y `C:/Users/alvar/wa-024b`, ramas `encargo/024-revision-completa-a` y `-b`.
- La etiqueta `antes-024` la pone A. Si B la encuentra puesta, la deja.
- Ficheros: `domain/Summary.kt` es solo de A. B usa `activeWarnings` sin cambiarla.
- `ESTADO.md`: cada parte actualiza solo su línea («024 parte A · fase: …» y «024 parte B · fase: …»).
- Cada parte escribe `entrega-A.md` o `entrega-B.md`. **La que fusiona la segunda** escribe `entrega.md`, de una página, juntando las dos, y borra las dos parciales.

### Parte A · pantallas
1. **Toques** · normal · Las decisiones de toque y la señal común de arriba: 24 h y cada hora llevan a su día, sol y luna a hoy, viento y humedad del día a su hoja, y lo que no se toca deja de parecer botón. Incluye que la tarjeta del polen salga si **algún** día de su hoja tiene polen, no solo hoy.
2. **Ajustes nuevo** · normal · La estructura de arriba, «Datos técnicos», «Acerca de» en pantalla propia y Ajustes accesible en cualquier estado. Con los fallos de Ajustes y Sitios de la lista (A-Aj).
3. **Cifras y textos coherentes** · normal · Hallazgos A-T: el resumen de hoy habla «del resto del día», «Sin lluvia» con el mismo umbral que la lista, la columna «Ahora» igual a la cifra grande, el arco del sol con `now`, «Del suroeste», formatos únicos y textos que chirrían. Con tests de las reglas en sus casos límite.
4. **Lo que se ve mal** · normal · Hallazgos A-V: iconos de la barra de estado según la escena, pie con contraste, «ahora» encima del «12», título del aviso, hueco vacío en 24 h sin lluvia, gotas sobre el aviso, nombres largos en Sitios, alturas iguales en viento y humedad, el morado de M3 en el `TimePicker` y las cabeceras de cada día sin foto durante 1,5 s.
5. **Accesibilidad** · rutinario · Hallazgos A-Acc, siguiendo el patrón de `clearAndSetSemantics` de la ficha de la luna (`WeatherCards.kt:184`): títulos como `heading()`, cada bloque leído como una frase, etiquetas en los campos de texto, progreso en las barras y estado de lo desplegable.

### Parte B · fondo
1. **Widget y notificación con dato viejo** · normal · El refresco que pide la alarma de respaldo repinta el widget aunque no haya red. La etiqueta de «sin conexión» del 4×1 y del 4×2 sale según la **edad del dato** (`now - fetchedAt`), no solo si falló el último intento. La notificación y el widget dicen «de ayer» cuando el dato es de ayer. Widget y notificación eligen el aviso con el mismo criterio (`activeWarnings`).
2. **Datos y red** · normal · Una lectura de `saved_places.json` que falla no se guarda como lista vacía ni se escribe encima. `AtomicFile` hace `sync` antes de renombrar. AEMET se cancela de verdad al pasar su tope (como `AirQualityClient`, o con `callTimeout`). La caché de `SnapshotStore` se actualiza dentro de `NonCancellable`. Un `null` suelto en las horas de Open-Meteo no tumba el refresco: se comprueba con un test y, si lo tumba, se arregla.
3. **IA y actualizador** · normal · `ReportCheck` compara cifras **con signo** (también «−»). El actualizador no instala si GitHub no da `digest`: la regla de `CLAUDE.md` es comprobar el SHA-256. Se revisa con descripciones de avisos de AEMET de ejemplo (inventadas, con el formato real) si la `descripcion` que va a la IA puede llevar nombres de zona; si puede, se le quitan antes de enviarla.

## Cómo se comprueba
- `check` en verde en cada parte y en `main` después de las dos fusiones.
- Tests nuevos, que fallen si se quita el arreglo:
  - Las reglas de `Summary` en sus límites: hoy por la tarde, llovizna por debajo de 1 mm, helada a las 08:30.
  - `windRows`/`humidityRows` de un día que no es hoy.
  - El día de una hora de la gráfica después de medianoche.
  - El formateador único de porcentaje.
  - La etiqueta del widget por edad del dato.
  - Lectura fallida de los sitios guardados sin escritura encima.
  - `ReportCheck` con −3 frente a 3.
  - El actualizador sin `digest`.
- En el emulador (parte A, con la demo), repetir la tabla «toqué X → pasó Y» del recorrido de la revisión. **Ninguna fila que parezca tocable puede acabar en «nada».** También:
  - Recorrer Ajustes, Datos técnicos y Acerca de.
  - Ajustes sin datos.
  - Escena de noche (barra de estado).
  - Letra a 1,3 en el día y en Sitios.
  - Capturas reducidas de principal, día y Ajustes en la carpeta del encargo.
- Parte B: el widget con la demo (`DemoReceiver`) y un dato de hace 6 h, que tiene que verse como viejo.

## Ayudas externas
Impeccable `audit` sobre Ajustes, Datos técnicos y Acerca de, si está instalado (parte A). Nada más.

## Trampas
- Dos `gradlew` a la vez **en la misma carpeta** dan rojos falsos. Con dos worktrees no pasa, pero el `check` final en `main` se corre con la otra parte parada.
- El emulador `PersonalOS` (`emulator-5554`) es de la parte A. B se comprueba con tests y, para el widget, después de que A haya terminado sus capturas, o en un emulador propio (`android.md`). `installDebug` de una parte pisa la app de la otra.
- La gráfica de 24 h se desliza de lado: el toque no puede romper el deslizamiento, ni el cambio de día del pager en la ventana del día.
- `ModalBottomSheet` vive en otra ventana: abrir la hoja de viento desde la ventana del día no puede usar `localPositionOf` contra la principal (véase «Trampas» en `CLAUDE.md`).
- Datos de la demo: todos los días con lluvia llevan 3,2 mm y las horas suman otra cosa (`DemoData.kt:174` y `:207`). Hay que hacerlos coherentes para que la demo no enseñe una contradicción que en datos reales no existe.
- El emulador está en UTC: «hora de allí» en los sitios españoles es cosa del emulador.
- El refresco del widget sin red solo se da por bueno en ColorOS. Eso es la pasada de Álvaro de después.

## Del usuario
- Nada antes de empezar.
- Después de la entrega, una pasada corta en el OPPO (con la beta 1.1.0):
  - Dejar el móvil una o dos horas sin cobertura (modo avión) y mirar que el widget dice que el dato es viejo.
  - Tocar las 24 horas, el sol, y el viento y la humedad dentro de un día.
  - Abrir Ajustes.

## Hallazgos
Lo encontrado por la revisión del 29-11-2026, con fichero:línea. Lo marcado «(sospecha)» se comprueba antes de arreglarlo.

### A-Aj · Ajustes y Sitios
- `MainViewModel.kt:601-603`: cambiar de proveedor o borrar la clave no limpia `testText`.
- `AiSection.kt:171` y `AiSettings.kt:59`: el «Último intento» es uno para todos los proveedores. Hay que guardarlo por proveedor o esconderlo al cambiar.
- `AiSection.kt:172`: «Último intento a las 10:15» no dice el día. Usar hoy, ayer o la fecha.
- `AiSection.kt:156`: «Borrar» la clave no pide confirmar. Usar una hoja como la de borrar un sitio.
- `AiSection.kt:256`: elegir un proveedor sin clave lo guarda al momento (sospecha: ¿apaga la IA que funcionaba?). Si es así, no cambiar hasta que haya clave.
- `strings.xml:107,178,183`: «1 llamadas». Usar plurals.
- `AiSection.kt:191` frente a `AiSettings.kt:120`: el contador de hoy no incluye las preguntas y el del mes sí. Contar igual.
- `UpdateSection.kt:154-158`: mientras busca, el botón se ve activo. Desactivarlo y poner un indicador.
- `MorningSection.kt:131,218`: el aviso de «Sin permiso» no se recalcula al volver a la app.
- `strings.xml:311` y `PlacesScreen.kt:156`: «Editar»/«Hecho» pasan a «Borrar sitios»/«Terminar».
- `PlaceCard.kt:143`: editando, tocar un guardado no hace nada y la postal de «donde estoy» sí abre. Que las dos hagan lo mismo y se note.
- `PlaceSearchUi.kt:167-175`: con 10 guardados, TalkBack sigue diciendo «Guardar y abrir…».
- `strings.xml:332`: el «10» está escrito a mano. Sacarlo de `MAX_SAVED`.
- `DeleteSheet.kt:96`: no hay botón para no borrar. Añadir «Dejar como está».
- `PlacesScreen.kt:140`: se escribe un estado mientras se pinta. Pasarlo a `LaunchedEffect`.
- `AiSection.kt:286` y `UpdateSection.kt:213`: los enlaces no parecen enlaces («Ver las novedades en GitHub»). Mismo estilo que en Acerca de.
- Horas y fechas en tres formatos (`SettingsScreen.kt:330`, `MorningSection.kt:116,252`, `UpdateSection.kt:322-323`): «07:30» y «8/6» frente a otros. Unificar.
- Demo: «Acerca de» dice «Versión 1.0.1 (23)» y «Versión de la app» dice «Instalada: 1.0.0 (500)». Desaparece al haber una sola versión; si la demo la finge, que sea coherente.

### A-T · Cifras y textos
- `Summary.kt:169-177`: «Resumen del día» de hoy da una «máxima» de las horas que quedan junto a la del día entero. Decir «el resto del día» y no llamarla máxima.
- `Summary.kt:209-211` frente a la franja (`DayPage.kt:302-324`): suma de mm por horas redondeada frente a `precipSumMm` con decimal. Que el resumen de un día entero use la misma cifra que la franja y la lista.
- `Summary.kt:28,60,153`: «Sin lluvia en los próximos 10 días» con días de 0,2–0,9 mm o 60 % en la lista. Mismo umbral que la lista.
- `Summary.kt:108-116`: «Helada esta noche» entre las 06:00 y las 10:00. Decir «esta mañana» o «ahora».
- «Sin Lluvia», con mayúscula, en el resumen del día.
- `Forecast.kt:31`: la columna «Ahora» solo toma la temperatura actual si el dato es de esa misma hora. Que coincida siempre con la cifra grande.
- `Header.kt:201` (sospecha): «22°» con «Máx 21°». La máxima mostrada nunca puede ser menor que la actual, ni la mínima mayor (en la demo, Navacerrada: −5° con «Mín -3°»). Usar el signo menos tipográfico como el resto.
- `Cards.kt:106`: el sol del arco se coloca con `fetchedAt`. Usar `now`, como la luna.
- `AirPollen.kt:65` frente a `:77`: en la ficha, «Buena 18» (esta hora); en la hoja, «Hoy · Regular 45» (la peor hora). Rotular la ficha como «ahora» o hacer coincidir los criterios.
- `Forecast.kt:78`: «3 °C más cálido que ayer a esta hora» pasa a «3° más que ayer».
- `Type.kt:144` `percent()`: «40%» frente a «40 %», y en los avisos «40%-70%». Un solo formato, «40 %» y «40–70 %».
- `MainScreen.kt:557`: el título fijo «Próximos 10 días» no cuadra con menos días. Poner el número real.
- `DayDetail.kt:77-78` y `DayPage.kt:389`: la flecha apunta hacia donde sopla y el texto dice de dónde viene. Escribir «Del suroeste · 17:00» y que se entienda que es la hora del máximo.
- `DayDetail.kt:70,79`: «No pasa de 5 km/h» pasa a «no llega a 5 km/h». «Rachas de 41» lleva unidad; la principal dice «rachas 45»: unificar. Luna: «Sale 01:44» frente a «Sale a las 02:47»: unificar.
- `DayDetail.kt:125`: «10 h 0 min de luz» pasa a «10 h de luz».
- `strings.xml:272-273` y `DayPage.kt:219-226`: «Esta noche se atrasa la hora» sale en cualquier página del domingo del cambio. Texto según el día.
- Rocío: 9° en la tarjeta y 10° en la hoja de humedad. Viento: el día dice «13 km/h · Noroeste · 16:00» sin decir que es el máximo. Hoja de aire: «Mañana» y «Mar 1» frente a «Lun» y «Mar» de la lista; la hoja de humedad dice «Mañana» sin aclarar si es la mañana o mañana.
- Textos que chirrían: «Lo que te enseño» (modelos) y «El dato llegó a tener 3 h 20 min» (refrescos). Reescribir en llano.
- Modelos (demo): los seis dan 22–24° y «Lo que te enseño» 26° con «Fiabilidad muy alta». Comprobar si es la demo o la regla; si es la regla, arreglarla.
- `DailyList.kt:142`: la lista oculta la probabilidad por debajo del 20 % y la ventana del día enseña «Lluvia 5 % · 0 mm». Misma regla.
- `MainScreen.kt:538`: con datos muy viejos sale una tarjeta «Resumen» que solo tiene la píldora. Sin frases, la píldora va fuera.
- `MainViewModel.kt:207` y `Moon.kt:126` (sospecha): el reloj de la pantalla puede quedarse hasta una hora atrás. Añadir un salto en cada hora en punto.
- `MainScreen.kt:503`: `localToday` no se usa. Borrarlo.
- `DayPage.kt:190`: la franja usa `snapshot.place.name` y la principal `savedName`. Pasar el mismo nombre.
- Nueva York a las 06:09, antes de amanecer, con postal de día (demo, sospecha).

### A-V · Lo que se ve mal
- Barra de estado: de noche, los iconos salen oscuros sobre el cielo (`MainActivity.kt:68`, `enableEdgeToEdge()` sin estilo según la escena). Claros sobre la escena siempre que el fondo sea la foto.
- Pie de la principal (`MainScreen.kt:585`): blanco sobre la arena clara, contraste de unos 1,6:1. Pasa a una línea corta con contraste suficiente; los créditos van a Acerca de.
- `DayLine.kt:101-108`: «ahora» se monta sobre «12» y otras marcas, y antes de la 01:00 se sale por la izquierda. Pendiente del 020.
- `DayLine.kt:94-99` (sospecha): una puesta después de medianoche deja la banda del sol en 9 px. Partirla en dos tramos, como la luna.
- Aviso rojo: el título deja la «h» sola en su línea («…40 mm en 1 / h»). Espacio duro entre número y unidad.
- «Próximas 24 horas» sin lluvia: media tarjeta vacía bajo la línea. No reservar el sitio de las barras si no hay.
- Gotas de la escena de lluvia pintadas encima de la tarjeta del aviso.
- Barras de lluvia por hora: miden mm, pero debajo lo primero que se lee es el %. Un 80 % sale con una barra mínima. Que se entienda qué mide.
- Sitios: nombres largos cortados («Las Palmas de Gran Can…»). Dos líneas o letra que se ajuste. Pendiente del 019.
- `WeatherCards.kt:89`: viento y humedad con alturas distintas. Usar `IntrinsicSize.Min` y `fillMaxHeight`.
- `DailyList.kt:127`: el nombre del día va sin `sceneText` y las cifras de su fila sí.
- Márgenes de 12 dp y radios de 26/22/18 frente a lo que dice `DESIGN.md` (16 y 28). Alinear las dos cosas.
- Al cambiar de día, la foto de la cabecera tarda unos 1,5 s y la tarjeta queda vacía. Que haya un fondo mientras carga.
- `TimePicker` con el morado de M3. Pendiente del 020.
- El círculo de rayas junto a «más cálido que ayer» parece un indicador de carga. Que se entienda qué es, o quitarlo.

### A-Acc · Accesibilidad (rutinario)
- Ningún título de tarjeta ni de sección es `heading()`.
- `WeatherCards.kt:154`: la ficha del sol no une su semántica, y la de la luna sí.
- `DayWindow.kt:250-251`: la pestaña se lee «X, 4». Usar `longDayLabel`.
- `DayPage.kt:315-317`: el cielo se lee dos veces. `DayPage.kt:301-305`: la máxima va sin «Máx». `DayPage.kt:385-408`: viento y humedad se leen sueltos.
- `AiSection.kt:323-341` y `PlaceSearchUi.kt:97-117`: el campo no tiene etiqueta.
- `SettingsScreen.kt:207,559`: la barra no da su progreso. `SettingsScreen.kt:452-483`: licencias no dice si está desplegado o plegado.
- `MainScreen.kt:585`: el enlace del pie mide menos de 48 dp.

### B · Fondo
- `RefreshScheduler.kt:53,72,76`, `RefreshAlarmReceiver.kt:21-29`, `WidgetModel.kt:46-48` y `WidgetFrame.kt:92-100`: sin red, el widget se queda con horas pasadas y sin etiqueta. La alarma solo encola un trabajo que exige red.
- `WeatherRepository.kt:224-227` y `AemetClient.kt:70,93-94`: `withTimeoutOrNull` sobre un `execute()` bloqueante no corta. También retrasa la notificación (`MorningWorker.kt:84`).
- `SavedPlacesStore.kt:43-52`, `SavedPlacesRepository.kt:48-56` y `AtomicFile.kt:19-24`: una lectura fallida se convierte en lista vacía y el siguiente guardado pisa los sitios. `AtomicFile` no hace `sync`.
- `ReportCheck.kt:38,111-115,122`: no mira el signo; con mínima de −3, «3°» pasa.
- `MorningText.kt:86-88` y `WidgetModel.kt:36`: «Datos de las 18:10» sin decir que son de ayer. Usar `dayWord`.
- `ApkCheck.kt:46`: sin `digest`, instala sin comprobar el SHA-256.
- `MorningText.kt:95-100` frente a `Summary.kt:195-198`: avisos elegidos con criterios distintos.
- `SnapshotStore.kt:37-42`: si se cancela en `write`, el disco y la memoria quedan distintos.
- Sospechas: la `descripcion` del aviso a la IA (`ReportFacts.kt:180`); un `null` en las horas de Open-Meteo (`OpenMeteoClient.kt:102-104,131-134`); el redondeo a 2 decimales en la costa, que podría dejar fuera un aviso (`AemetClient.kt:174`). Esta última solo se apunta en la entrega: cambiarla tocaría la regla de privacidad.
