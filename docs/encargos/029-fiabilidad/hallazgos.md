# 029 · Hallazgos

Detalle de la auditoría del 23-12-2026 sobre la 1.1.0. Las rutas sin prefijo cuelgan de `app/src/main/java/com/trastealabs/tiempo/`. El `plan.md` dice qué se hace y qué no. Si algo de aquí no coincide con el plan, manda el plan. Las líneas son las del commit `81bd7d3`.

## Bloque 1 · Refresco y ubicación

### F1 · El mismo refresco se hace dos veces cada media hora, y otra más cada vez que se abre la app, aunque el dato tenga minutos.
`refresh/WeatherRepository.kt:135` · gravedad media · esfuerzo pequeño

- Qué pasa: `mutex.withLock { refreshLocked(trigger) }` no mira nunca `previous.snapshot.fetchedAt`. El trabajo periódico (30 min) y la alarma de respaldo (RefreshAlarmReceiver.kt:24, cada 30 min) hacen cada uno el refresco entero: ubicación, Open-Meteo y RSS de AEMET. `MainViewModel.onStart()` llama a `refresh()` siempre para «donde estoy», mientras que los sitios guardados sí se saltan si tienen menos de 30 min. La cuenta ya se hizo en la spec 003 del repo privado: 106 previsiones al día en el peor caso frente a 58. No he encontrado ninguna decisión que pida las dos. Leído en el código, sin medir la batería.
- Arreglo propuesto: Dentro del mutex, volver a leer lo guardado. En BACKGROUND, si `fetchedAt` tiene menos de unos 20 min y el último intento no falló, devolver Ok sin pedir nada (y apuntarlo en el registro). En `onStart`, saltar si tiene menos de 2-5 min. Deslizar para actualizar refresca siempre. La alarma se queda como respaldo, que es lo decidido.
- **Corrección de la verificación (manda):** Saltar con un umbral de 10 a 12 min, no de 20. Con 20, un trabajo en T y una alarma saltada en T+19 dejan el siguiente refresco hacia T+71 min en ColorOS y se rompe la regla de que el dato nunca pase de 1 h (otra salida es rearmar la alarma a 30 min del último refresco bueno). El refresco saltado no se apunta como bueno en RefreshLog, porque falsearía el «peor hueco», así que hace falta un resultado propio o no apuntarlo. Aunque se salte la descarga hay que repintar el widget y seguir pidiendo fiabilidad y parte, que tienen su propia regla de «toca». No saltar si el último intento falló, si no hay datos o si la edad sale negativa por un cambio de reloj. Deslizar con el dedo descarga siempre.

### REN-02 · Cada refresco carga en memoria los 248.000 lugares del mundo para volver a averiguar el nombre del mismo sitio
`refresh/WeatherRepository.kt:177` · gravedad media · esfuerzo pequeño

- Qué pasa: `val nearest = withContext(Dispatchers.Default) { places.nearest(position) }` se llama siempre, aunque `position` sea igual a `previous.snapshot.place.position`, que ya trae nombre y país. La primera llamada del proceso lee `places.tsv` entero (PlaceIndex.kt:58-116). He contado 8,0 MB de texto, 248.492 lugares y 3.881 regiones. La lista se queda en memoria mientras viva el proceso, con dos textos por lugar (nombre y clave en minúsculas, distintos en casi todos), 4 tablas de referencias, 2 de Double y 2 de Int. Calculo unos 25 MB retenidos, más la basura de leer 250.000 líneas. La descarga de la previsión (línea 179) no empieza hasta que acaba la carga. Pasa en cada arranque en frío, porque MainActivity.onStart llama a refresh, y en cada proceso nuevo del trabajo de 30 minutos.
- Arreglo propuesto: Paso 1, pequeño y con casi todo el beneficio. Si `position == previous.snapshot?.place?.position`, reutilizar `previous.snapshot.place` y no tocar la lista, con un test de que no se llama a `nearest`. Paso 2, que `nearest` recorra el fichero sin guardar los textos cuando la lista no esté ya cargada para buscar. Paso 3, junto con REN-15, coordenadas en Short o Float y los nombres en un solo bloque de bytes. Medir con `adb shell dumpsys meminfo` de la dev sobre MainActivity tras un refresco, porque `medir.sh memoria` abre la demo y no carga la lista. También con `medir.sh arranque` y con la hora de cada línea en Ajustes, «Refrescos».
- **Corrección de la verificación (manda):** El paso 1 (no buscar el nombre si la posición redondeada es la misma) basta y es bueno. Así se conserva el nombre guardado aunque una versión nueva traiga otra lista, lo que es aceptable o se resuelve guardando la versión de la lista. Los otros dos pasos son opcionales. Si se reordena la lista hay que mantener el desempate actual (ver REN-15).

### F3 · Con la ubicación del móvil apagada, abrir la app o deslizar no actualiza nada y no lo dice, aunque el segundo plano sí sabe hacerlo.
`refresh/WeatherRepository.kt:169` · gravedad media · esfuerzo pequeño

- Qué pasa: `Trigger.APP -> location.current() ?: location.lastKnown()` acaba en `NoLocation` si los dos son null, mientras que BACKGROUND (171-173) recurre a `previous.snapshot?.place?.position`. `NoLocation` no marca `lastAttemptFailed`, y en `MainViewModel.hereState` mientras haya snapshot se pinta `Content` y el resultado `NoLocation` se ignora. El test «sin ninguna ubicación no descarga ni toca lo guardado» solo cubre el caso sin nada guardado.
- Arreglo propuesto: En APP, añadir el mismo respaldo `?: previous.snapshot?.place?.position`, y dejar `NoLocation` solo para cuando no hay nada guardado. Convendría que la pantalla diga que es el último sitio conocido. Test nuevo con snapshot y sin ubicación.
- **Corrección de la verificación (manda):** Además de usar el sitio guardado, cubrir el caso sin permiso (por ejemplo «Solo esta vez» ya caducado). `refreshHere(allowed=false)` en MainViewModel, líneas 539-540, vuelve sin hacer nada y la pantalla sigue con el dato viejo sin decirlo. Con datos guardados debería refrescar ese sitio igual y avisar de que la ubicación está apagada o sin permiso.

### F4 · Si Open-Meteo falla, los avisos nuevos de AEMET que sí llegaban se tiran.
`refresh/WeatherRepository.kt:205` · gravedad media · esfuerzo medio

- Qué pasa: `Triple(weather.fetch(position), aemet?.await(), airCall?.await())` va dentro de un `coroutineScope`: si `weather.fetch` lanza, se cancela la descarga de AEMET. El catch de 184-188 guarda `previous.copy(lastAttemptFailed = true)` con los avisos viejos. AEMET y Open-Meteo son servicios distintos, y que uno caiga no dice nada del otro.
- Arreglo propuesto: Separar los dos resultados. Si falla la previsión, esperar igualmente a AEMET (ya tiene tope de tiempo) y guardar `previous.snapshot` con los avisos nuevos y `lastAttemptFailed = true`, solo si es el mismo sitio.
- **Corrección de la verificación (manda):** Guardar los avisos solo si son del mismo sitio y la misma posición que lo guardado. La hora de los avisos tiene que ser la de ahora, porque hoy `withWarnings` copia la de la previsión, que en este caso es la vieja. El resultado sigue siendo «sin conexión» para la previsión. Hay que cambiar los dos tests a propósito y tener en cuenta que el refresco de la mañana se corta a los 25 s y AEMET puede tardar 30.

### F6 · La ubicación depende solo de los servicios de Google: en un móvil sin ellos «donde estoy» no funciona nunca, y no se avisa en ningún sitio.
`data/LocationSource.kt:25` · gravedad media · esfuerzo medio

- Qué pasa: `LocationServices.getFusedLocationProviderClient(context)` es la única fuente. Si falla, `current()` y `lastKnown()` devuelven null. README y PRIVACY no mencionan los servicios de Google. Además `lastKnown()` (47-54) no tiene tope de tiempo, al contrario que `current()`: si esa consulta no contestara nunca, el refresco se quedaría con el `mutex` cogido. No probado en un móvil sin servicios de Google.
- Arreglo propuesto: Si los servicios de Google no están o fallan, usar `LocationManager` de Android (proveedores FUSED y NETWORK, disponibles desde API 31), sin dependencia nueva. Poner a `lastKnown()` un tope de unos 5 s.

### F7 · El filtro de avisos de AEMET usa la posición redondeada y en la costa puede caer en el mar y perder el aviso.
`data/AemetClient.kt:85` · gravedad media · esfuerzo pequeño

- Qué pasa: `alert.areaContaining(position)` exige que el punto esté dentro del polígono (línea 135), y la posición llega redondeada a 2 decimales desde WeatherRepository.kt:174, que son hasta unos 550 m de norte a sur. El 024 lo dejó apuntado como pendiente porque «cambiarla tocaría la regla de privacidad». El arreglo de aquí no la toca, porque este filtro se hace dentro del móvil y no necesita más precisión.
- Arreglo propuesto: Si ningún polígono contiene el punto, dar por buena la zona cuyo borde esté a menos de 1 km. La posición sigue redondeada y nada nuevo sale del móvil. Test con un polígono inventado y un punto a 300 m fuera.
- **Corrección de la verificación (manda):** No aplicar una tolerancia de 1 km a los polígonos con aviso. La app descarta las zonas en verde, así que «ningún polígono contiene el punto» también le pasa a quien vive en una zona sin aviso pegada a otra que sí lo tiene, y recibiría un aviso que no es suyo. Lo limpio es usar la posición exacta solo en memoria para este filtro, sin guardarla ni enviarla, y seguir comparando lo guardado con la redondeada. La otra vía es aplicar la tolerancia solo si el punto no cae en ninguna zona contando también las verdes, tras comprobar que el fichero de AEMET las trae todas.

### F9 · Cada refresco pide una posición recién calculada, aunque el móvil tenga una de hace pocos minutos.
`data/LocationSource.kt:39` · gravedad baja · esfuerzo pequeño

- Qué pasa: `getCurrentLocation(PRIORITY_BALANCED_POWER_ACCURACY, token)` usa los valores por defecto. La referencia de Google de `CurrentLocationRequest.Builder` dice que la edad máxima aceptada es de 10 segundos, así que casi nunca vale la que ya hay. La espera, de hasta 10 s, va antes de pedir nada a la red.
- Arreglo propuesto: Usar `CurrentLocationRequest` con `setMaxUpdateAgeMillis` de unos 15 min en segundo plano y 1-2 min al abrir la app, y `setDurationMillis` de 10 s.
- **Corrección de la verificación (manda):** Una edad de 15 min vale solo en segundo plano. Al abrir la app, 1 o 2 min como mucho, o al llegar a otro sitio saldría el tiempo del anterior.

### F12 · Si el reloj del móvil estuvo adelantado y se corrige, la fiabilidad y la espera de la IA se quedan paradas hasta esa fecha futura.
`domain/ReliabilityRules.kt:41` · gravedad baja · esfuerzo pequeño

- Qué pasa: `now - last.fetchedAt >= every` y `now - it < RETRY_AFTER_FAILURE_S` (línea 36) con una fecha guardada en el futuro dan una edad negativa: nunca toca pedir y siempre se está esperando. Pasa lo mismo en ReportRepository.kt:183 y en la edad del dato de WidgetModel.kt:68. `airDue`, `savedRefreshDue` y `updateCheckDue` sí tratan las edades negativas.
- Arreglo propuesto: Tratar una edad negativa como «toca pedir», igual que en los otros tres sitios. Tests con `now` anterior a lo guardado.

### F18 · Si falla la lectura de la última previsión, la app la da por inexistente hasta que se reinicia.
`data/SnapshotStore.kt:54` · gravedad baja · esfuerzo pequeño

- Qué pasa: `catch (e: IOException) { EMPTY }` y ese vacío se queda en la memoria (línea 35). Si el refresco siguiente falla, `store.write(previous.copy(lastAttemptFailed = true))` escribe el vacío encima de una previsión que estaba bien en el disco. En los sitios guardados esto se arregló en el 024, aquí no.
- Arreglo propuesto: Distinguir «ilegible por formato» de «no se pudo leer»: con IOException no guardar el vacío en memoria ni escribir encima.
- **Corrección de la verificación (manda):** No guardar el vacío en memoria sin más deja la pantalla cargando para siempre, porque el flujo solo emite lo que hay en memoria. Hay que emitir el vacío sin recordarlo, como ya hace RefreshLog, y no escribir en disco el «último intento fallido» si no se pudo leer lo anterior.

## Bloque 2 · Arranque y escena

### REN-03 · Al abrir en frío se ve primero el cielo de nubes y se va fundiendo hacia el cielo real, y las dos fotos se leen en el hilo principal
`ui/scene/SceneBackdrop.kt:253` · gravedad media · esfuerzo medio

- Qué pasa: `val currentImage = remember(current.photo, size, photos) { ... photos.get(...) }` llama a `BitmapFactory.decodeResource` (PhotoCache.kt:52) dentro de la composición. `uiState` empieza en `Loading`, así que MainScreen.kt:172 pide `LOADING_PHOTO` (nubes) y se decodifica una foto de 1080 × 2400, 10,4 MB, que el velo de entrada tapa del todo (Intro.kt:99, `waiting`). Al llegar los datos se decodifica la buena y las líneas 243-252 la funden durante 1.200 ms. El velo se va en 420 ms (Intro.kt:32), y en ese momento la foto nueva va solo por el 35 %. Quedan unos 0,8 s de mezcla a la vista. `bench.sh arranque` no lo ve porque la demo entra ya con datos.
- Arreglo propuesto: Mientras el velo tapa (`intro` esperando), no pedir foto. La primera foto con datos entra directa, sin fundido, porque el velo ya hace de transición. Leer las fotos en `Dispatchers.IO` con `produceState`, como ya hace DayBand, y guardar el fundido para los cambios de verdad. Se mantiene la foto de nubes cuando no hay velo (sin animaciones, sin permiso o sin datos), que es lo decidido. Medir con `medir.sh arranque` y framestats de los primeros 1.500 ms de MainActivity (`python tools/framestats.py --slow --first 1500`), y con un vídeo corto del arranque de noche.
- **Corrección de la verificación (manda):** Es buena la idea de no pedir foto bajo el velo y que la primera con datos entre directa, también con sus efectos. Pero leerla en segundo plano con produceState dejaría que el velo se fuera sobre un fondo vacío. O el velo espera a que la foto esté, o la primera se lee como ahora pero a mitad de tamaño (REN-04). Sin velo de entrada debe seguir la foto de nubes en carga, porque lo comprueban MainScreenTest y SceneBackdropTest.

### REN-05 · La niebla, la lluvia y el destello del sol se fabrican punto a punto en el hilo principal mientras se compone la pantalla
`ui/scene/SceneBackdrop.kt:328` · gravedad media · esfuerzo medio

- Qué pasa: `remember(enabled, effects, size, density, clouds) { LightLayer(...) }` ejecuta en composición lo de LightLayer.kt:137-149. Con niebla, `List(3) { fogBank(it) }` recorre 3 imágenes de unos 300 × 80, 92 y 104 puntos (LightLayer.kt:530-560). Cada punto pide de 11 a 16 evaluaciones de ruido, más de un millón en total con cuentas en Double. Con lluvia son 2 mosaicos con unas 220 rayas y sus repeticiones, más la bruma con desenfoque. En el perfil de base hay 0 reglas de `fogBank`, así que la primera vez corre sin compilar. Las medidas del repo solo desplazan y arrancan con lluvia, nunca con niebla.
- Arreglo propuesto: Todo está quieto y siempre es igual, así que la niebla puede ir ya hecha en el APK como webp pequeño generado por `tools/build_skies.py`, igual que `sky_cloud_layer`. Lo demás se crea en `Dispatchers.Default` y entra con un fundido corto o bajo el velo de entrada. Medir añadiendo un parámetro de escena a `bench.sh arranque` y a `medir.sh desplazar` y pasando FOG, RAIN y SUN_MILD antes y después.
- **Corrección de la verificación (manda):** La niebla depende del ancho de la pantalla en dp, pero una imagen webp fija sirve porque se estira. Si se prefiere calcularla, crear la capa entera en Dispatchers.Default y que entre bajo el velo de entrada para que no se vea aparecer.

### REN-04 · Las fotos del cielo se cargan a cuatro veces los píxeles que necesitan
`ui/scene/PhotoCache.kt:29` · gravedad baja · esfuerzo pequeño

- Qué pasa: `sampleFor(PHOTO_WIDTH, PHOTO_HEIGHT, widthPx, heightPx)` da 1 en un móvil de 1080 de ancho, o sea 10,4 MB por foto. Son degradados muy suaves, de 6 a 21 KB cada webp. He reducido las 14 fotos a 540 × 1200 y las he vuelto a ampliar con filtro bilineal, el mismo que usa la app (`FilterQuality.Low`). La diferencia máxima en cualquier píxel es de 4 sobre 255 y el parecido va de 55 a 67 dB, invisible a la vista. Además la caché guarda 3 entradas por número y no por tamaño (línea 18). La principal, la capa de nubes y las 3 páginas de la ventana del día suman hasta 5, así que al ir y volver entre días se releen fotos. DayPage.kt:300 ya anota esperas de «hasta 1,5 s al cambiar de día».
- Arreglo propuesto: Lo rápido es pedir la mitad en SceneBackdrop.kt:254 y 257 (`size.width / 2, size.height / 2`), que además comparte entrada con la franja de hoy, y subir la capacidad de la caché a 8. Lo completo es que `tools/build_skies.py` escriba las fotos a 540 × 1200 y ajustar `PHOTO_WIDTH`, `PHOTO_HEIGHT`, el `SAMPLE` de SecondaryBackdrop y la franja de las postales. Así también se decodifica antes, y el APK baja unos 80 KB. Medir con `medir.sh memoria` y `medir.sh dias`, y comprobar con `tools/comparar_capturas.py` y `tools/medir_niveles.py` que nada cambia a la vista.
- **Corrección de la verificación (manda):** Pedir la mitad en SceneBackdrop.kt:254 y 257 funciona en pantallas de 1080 px. En las de 1440 px sampleFor sigue dando 1, y para esas habría que reducir los ficheros. Subir la caché a 6-8 fotos solo a la vez que se reducen.

### REN-06 · El fondo desenfocado de Ajustes y Sitios se sigue calculando en el hilo principal justo al empezar la transición
`ui/scene/SecondaryBackdrop.kt:51` · gravedad baja · esfuerzo medio

- Qué pasa: `val image = remember(photo) { SecondaryScenes.get(context, photo, look.sceneVeil).asImageBitmap() }` decodifica la foto y hace 3 pasadas de desenfoque en dos sentidos y 3 canales sobre 135 × 300 puntos (líneas 119-148), dentro de la composición. Es el pendiente que apunta ESTADO.md. La entrega del 024 (línea 37) dice que en el emulador la debug dio un ANR con `SecondaryBackdrop.boxBlur` en el hilo principal. Se guarda por foto, así que pasa una vez por proceso y por cielo.
- Arreglo propuesto: Lo mejor es no calcularlo en el móvil. `tools/build_looks.py` ya fija el velo de cada foto y puede escribir las 14 escenas desenfocadas y veladas, imágenes de 135 × 300 muy ligeras. Se borra el código de desenfoque y su caché. Si se prefiere no añadir ficheros, precalcular la de la foto actual en `Dispatchers.Default` después del primer contenido y enseñar el color del velo mientras llega. Medir con `sh tools/medir.sh transiciones <etiqueta> Ajustes` y con `Sitios`, mirando los tirones de la primera pasada con el proceso recién abierto.
- **Corrección de la verificación (manda):** Mejor la segunda opción, calcular el fondo borroso en Dispatchers.Default en cuanto hay foto. SecondaryScenes.get ya está sincronizado y guarda el resultado. Es un cambio pequeño, no añade 14 ficheros y no rompe SecondaryBackdropTest.

### REN-08 · Cada letra que se escribe en el buscador, y cada minuto que pasa, rehace todas las tarjetas de la principal aunque no se vean
`ui/MainScreen.kt:258` · gravedad baja · esfuerzo pequeño

- Qué pasa: `CompositionLocalProvider(LocalGlassRain provides GlassRain(effects))` crea un `GlassRain` nuevo cada vez que se recompone MainScreen, visto también en el bytecode. La clase no tiene `equals` (RainOnGlass.kt:137) y el local compara por igualdad, así que invalida todas las tarjetas que lo leen, llueva o no. MainScreen se recompone con cada cambio de `search`, `askState`, `update` y `settingsPanel`, que late cada minuto (MainViewModel.kt:355-360), porque todos se leen en la raíz (MainActivity.kt:76-81). La principal sigue compuesta bajo Ajustes y Sitios (ScreenHost.kt:212-232). Con lluvia sale más caro. `rainOnGlass(effects, ...)` no es composable y crea una lambda nueva en cada pasada, y `DrawWithCacheElement` de Compose 1.12.1 compara esa lambda por identidad, así que se recalculan las gotas de cada tarjeta.
- Arreglo propuesto: Una línea lo quita casi todo, `val rain = remember(effects) { GlassRain(effects) }`, y pasar `rain`. Hacer `@Composable` la versión de `rainOnGlass` que recibe `effects`, o guardar su lambda con `remember`. Después, leer `search` y `placeCards` solo dentro de Sitios y `settingsPanel` solo dentro de Ajustes, pasándolos como función o como flujo. Medir con `medir.sh transiciones <etiqueta> Buscador` y dejando la principal quieta 2 minutos con `dumpsys gfxinfo` (la prueba `quieta` dura 30 s y puede no ver el latido).

### REN-11 · Los datos para la inteligencia artificial se calculan en el hilo principal aunque nadie haya puesto clave
`ui/MainViewModel.kt:340` · gravedad baja · esfuerzo pequeño

- Qué pasa: `visibleReport(shown.second, reportFacts(state.snapshot, state.now, zone)?.basis)` evalúa `reportFacts` siempre, también cuando `shown.second` es null porque no hay parte. Con clave se calcula otra vez en `askEntryOf` (línea 368). Todo corre en `viewModelScope`, o sea en el hilo principal, en cada emisión del estado, y REN-10 multiplica esas emisiones.
- Arreglo propuesto: Llamar a `reportFacts` solo si hay parte guardado o clave, calcularlo una vez por pareja de previsión y hora y pasar el resultado a los dos sitios. Poner `flowOn(Dispatchers.Default)` antes del `stateIn`, vigilando que los tests del ViewModel sigan con su dispatcher. Medir con `medir.sh arranque`.
- **Corrección de la verificación (manda):** Arreglo mínimo, calcular las cifras solo si hay parte, con shown.second?.let { visibleReport(it, reportFacts(...)?.basis) }. El flowOn no hace falta y puede traer de vuelta carreras a MainViewModelTest.

### REN-13 · La lista de 10 días recorre todas las horas de la previsión una vez por cada día para elegir el icono
`domain/Forecast.kt:50` · gravedad baja · esfuerzo pequeño

- Qué pasa: `dayIconSky` filtra `hourly` completo y por cada hora crea una fecha con zona y un texto (`local.toLocalDate().toString() == date`). DailyList.kt:140 lo llama sin `remember` en cada una de las 10 filas, dentro del primer fotograma con contenido. Son unas 2.600 fechas y textos. La ventana del día lo repite para la franja, el panel y los modelos.
- Arreglo propuesto: Una función que recorra las horas una sola vez y devuelva el cielo por fecha, con la misma regla y los mismos tests, guardada con `remember(snapshot)` en ContentScreen y pasada a las filas. Medir con `medir.sh arranque` y con `medir.sh dias`, en los primeros fotogramas.
- **Corrección de la verificación (manda):** Agrupar las horas por fecha una sola vez, como propone. Incluir también el widget 4×3, que repite lo mismo en widgetDays (WidgetFrame.kt).

### REN-14 · La conexión a internet se prepara en el hilo principal en cada arranque del proceso, también cuando solo se despierta el widget
`WeatherApp.kt:118` · gravedad baja · esfuerzo pequeño

- Qué pasa: `http = OkHttpClient.Builder()...build()` está en `onCreate`. Comprobado en el bytecode de okhttp 4.12.0. El constructor llama a `Platform.platformTrustManager()`, `newSslSocketFactory` y `CertificateChainCleaner.get`, es decir, monta los certificados del sistema. En el mismo `onCreate` se leen además tres ficheros de preferencias que bloquean hasta estar en memoria (líneas 117, 159 y 177). No he medido cuánto suma en el OPPO.
- Arreglo propuesto: Hacer perezosos el cliente y lo que cuelga de él, por ejemplo pasando a los clientes un `Call.Factory` que cree OkHttp en la primera llamada, que ya ocurre en segundo plano. Mirar antes con una traza si merece la pena. Medir con `medir.sh arranque`, 10 arranques fríos antes y 10 después.
- **Corrección de la verificación (manda):** aemetHttp y aiHttp salen de http.newBuilder(), así que también tienen que crearse solo al usarse, y quien los recibe debe pedirlos en ese momento. Si no, no se gana nada.

### REN-16 · La luna se calcula a 512 puntos para pintarse a unos 200 en la app y a menos de 70 en el widget
`ui/scene/MoonRenderer.kt:19` · gravedad baja · esfuerzo pequeño

- Qué pasa: `const val MOON_PX = 512`. La principal la pinta con 70 dp de diámetro (SceneBackdrop.kt:57), unos 210 px en el OPPO, la ventana del día a 40 dp y el widget con un disco de 22 dp o menos (WidgetPainter.kt:102-120). MoonCache guarda para siempre hasta 4 lunas de 1 MB más la cara de otro MB (MoonCache.kt:36-46). Su comentario dice unos 60 ms la primera vez, repartidos en todos los núcleos, y el widget lo repite en cada proceso nuevo de noche.
- Arreglo propuesto: Bajar `MOON_PX` a 320, que da un disco de 312 px y sobra para 70 dp hasta 4 px por dp, y guardar 2 lunas en vez de 4. Son 2,5 veces menos puntos. Comprobar con `tools/comparar_capturas.py` en NIGHT_CLEAR y con la hoja de contactos de los widgets. Medir con `medir.sh memoria`, que ya usa NIGHT_CLEAR, y con el registro «MoonBench» de la debug.
- **Corrección de la verificación (manda):** litMoon calcula el relieve con un salto fijo de 3 px (MoonRenderer.kt:113-114). A 320 px hay que escalarlo a unos 2 px o la luna cambia de aspecto. Comparar antes y después, porque es la firma de la app.

### C12 · La capa de luz del cielo dibuja dos veces cada nube, y una de ellas cae entera fuera de la pantalla
`ui/scene/LightLayer.kt:196` · gravedad baja · esfuerzo pequeño

- Qué pasa: Desde que las nubes están quietas, `off = 0f` (línea 188) y el bucle `for (x in listOf(off - bw, off))` pinta una copia en x = -bw, siendo bw el doble del ancho. Pasa lo mismo con `hOff` (286-288) y con los bancos de niebla que van hacia la derecha (212-214). También sobran `VeilPass.speed` (100, 131, 133), que no lee nadie, `LightStar.lo`, `period` y `phase` (86) y `cloudV` (280).
- Arreglo propuesto: Dejar un solo dibujo donde el desplazamiento es 0 y borrar los campos sin uso. En los bancos de niebla hacia la izquierda (`off = bw / 2`) hace falta solo la copia que cae en pantalla. Comparar antes y después con `tools/comparar_capturas.py`, tiene que salir idéntico.
- **Corrección de la verificación (manda):** Trampa al borrar los campos de `LightStar`. Las estrellas salen de un generador en serie (línea 91), y `lo`, `period` y `phase` gastan tres números por estrella. Si se quitan sin más, las estrellas cambian de sitio desde la segunda. Hay que dejar tres `r.next()` sueltos por estrella. Con `VeilPass.speed` y `cloudV` no hay problema. En la niebla hacia la izquierda la copia buena es la de x = -ancho.

## Bloque 3 · Navegación y estado

### C1 · Tocar el widget con Ajustes, Sitios o la ventana de un día abierta no lleva a «donde estoy»
`ui/MainActivity.kt:130` · gravedad media · esfuerzo pequeño

- Qué pasa: El widget abre con CLEAR_TOP y SINGLE_TOP (widget/WidgetFrame.kt:244-247), así que la actividad viva recibe `onNewIntent`, y `openHereIfAsked` solo hace `viewModel.select(PlaceRef.Here)`. Lo que hay encima lo mandan banderas de MainScreen que nadie toca, `settingsOpen` (MainScreen.kt:187), `placesOpen` (:195) y `dayDate` (:246). DESIGN.md línea 49 dice «Tocar el widget abre la app en «donde estoy», también si estaba abierta en un sitio guardado». Las pruebas de MainActivityTest solo miran `selected`, no lo que se ve. La notificación de la mañana no lo sufre porque va sin SINGLE_TOP (refresh/MorningNotifier.kt:45-46) y, según la documentación de Intent, eso cierra la actividad y la crea de nuevo.
- Arreglo propuesto: Que el ViewModel dé una señal de «abrir en donde estoy» (un contador que suba en `openHereIfAsked`) y que MainScreen, al cambiar, ponga `settingsOpen`, `placesOpen` y `focusUpdate` a false, y `dayDate`, `sheetWarningId`, `hourlySheet`, `daysSheet` y `askFor` a null. Un test por cada pantalla abierta. De paso, que la notificación use el mismo `widgetOpenIntent` para que las dos entradas se porten igual.
- **Corrección de la verificación (manda):** El contador tal cual trae otro fallo. Un `LaunchedEffect(contador)` también corre al componer de nuevo, y el ViewModel sobrevive al giro, así que tras tocar el widget una vez, cada giro cerraría Ajustes o el día (el mismo tipo de error que ya se arregló en el 025). Tiene que ser un aviso de un solo uso, por ejemplo un `Channel(CONFLATED)` en el ViewModel recogido con `receiveAsFlow()` en un `LaunchedEffect(Unit)`. Al llegar, poner a falso o a null lo que dice el hallazgo. Añadir un test que toque el widget, abra Ajustes, recree la actividad y compruebe que Ajustes sigue abierto.

### C4 · Tras cerrar Android la app por su cuenta, la ventana del día reaparece con el día de otro sitio
`ui/MainScreen.kt:237` · gravedad baja · esfuerzo pequeño

- Qué pasa: `dayDate` se guarda (`rememberSaveable`, línea 246) pero el sitio elegido empieza siempre en `PlaceRef.Here` (MainViewModel.kt:193, decisión H9). El efecto de las líneas 237-243 limpia `sheetWarningId`, `hourlySheet` y `daysSheet` cuando aún no hay datos, y se deja `dayDate`.
- Arreglo propuesto: Añadir `dayDate = null` a ese efecto. Girar no se ve afectado porque el ViewModel sigue vivo y los datos no faltan. Test con `StateRestorationTester`, que hoy solo se usa en ScreenHostTest.
- **Corrección de la verificación (manda):** Poner `dayDate = null` en ese efecto lo arregla, pero quita algo que hoy va bien, que es recuperar el día de «donde estoy» tras una muerte del proceso. Es mejor guardar junto a la fecha el sitio con que se abrió (ya existe `PlaceRefSaver` en la línea 732) y cerrar la ventana solo si el sitio que se ve es otro, igual que hace `askFor` en la línea 224. Eso evita también que la ventana enseñe el día de otro sitio en C1.

### C6 · El ViewModel se queda agarrado a la primera pantalla después de girar el móvil
`ui/MainActivity.kt:40` · gravedad baja · esfuerzo pequeño

- Qué pasa: `hasLocationPermission = ::hasLocationPermission` (línea 40) y `notificationsAllowed = ::hasNotificationPermission` (línea 51) son referencias ligadas a esta actividad, y la función de la línea 52 también la captura al leer `applicationContext`. El ViewModel sobrevive a girar, así que la actividad vieja no se libera.
- Arreglo propuesto: Sacar las dos comprobaciones a funciones que reciban un `Context` y pasarles el de la aplicación, guardado en una variable antes de crear el ViewModel.

### C7 · Si se negó la ubicación una vez, girar el móvil vuelve a sacar la pregunta y gasta la última oportunidad
`ui/MainActivity.kt:119` · gravedad baja · esfuerzo pequeño

- Qué pasa: `onCreate` llama siempre a `requestLocationPermission()` si falta el permiso, y `askedForPermission` (línea 58) es una variable de la actividad que se pierde al recrearla. En Android 11 o superior, dos negativas seguidas hacen que el sistema deje de preguntar.
- Arreglo propuesto: Preguntar solo si `savedInstanceState == null`, o guardar `askedForPermission` en el estado. El botón de la pantalla sin permiso sigue pidiéndolo.
- **Corrección de la verificación (manda):** Hacer las dos cosas, no una u otra. Si solo se mira `savedInstanceState == null`, tras girar `askedForPermission` sigue perdido, y con el permiso ya negado del todo el primer toque del botón «dar permiso» no haría nada visible (Android contesta que no sin enseñar el diálogo) y haría falta un segundo toque para llegar a los ajustes. Guardar `askedForPermission` en `onSaveInstanceState`, recuperarlo en `onCreate` y preguntar solo si aún no se ha preguntado.

### PLAT-19 · Lo que oculta la pantalla de detrás a TalkBack no oculta su contenido, y además ya no hace falta
`ui/MainScreen.kt:264` · gravedad baja · esfuerzo pequeño

- Qué pasa: `Modifier.semantics { hideFromAccessibility() }` se pone en la caja que envuelve la principal. En las fuentes actuales de Compose (`SemanticsNode.isHidden`) la marca vale para ese nodo, no para sus hijos. El comentario dice «ya no son ventanas modales», pero desde entonces la ventana del día y todas las hojas son `ModalBottomSheet`, que van en su propia ventana y TalkBack se queda en ella. Los dos tests de `MainScreenTest.kt` (desde la línea 354) buscan la marca en los padres, así que pasan sin probar lo que dicen. He mirado la rama principal de AndroidX, no la 1.12.1 exacta.
- Arreglo propuesto: Borrar `coverOpen`, el modificador y esos dos trozos de test, tras una comprobación rápida con TalkBack en el emulador.
- **Corrección de la verificación (manda):** Del primer test conservar la comprobación del título de panel («Detalle del día»), que sí vale.

## Bloque 4 · Parte de la mañana, IA y actualizador

### F5 · En Android 12 la notificación de la mañana no usa alarma exacta y puede llegar hasta una hora tarde.
`app/src/main/AndroidManifest.xml:12` · gravedad baja · esfuerzo pequeño

- Qué pasa: Solo se declara `USE_EXACT_ALARM`, que existe desde Android 13 (API 33), y la app admite desde API 31. En Android 12 y 12L `canScheduleExactAlarms()` da false y `RefreshScheduler.kt:118-121` cae en `setAndAllowWhileIdle`. La guía oficial de alarmas dice que desde Android 12 una no exacta se entrega «dentro de una hora», y más tarde con ahorro de batería o Doze. El comentario del manifiesto («se concede al instalar») no vale para esas versiones.
- Arreglo propuesto: Añadir `<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" android:maxSdkVersion="32"/>`. La referencia de Android recomienda ese tope cuando se usa el otro permiso desde API 33. En Android 12 debería venir concedido de fábrica, cosa que hay que comprobar en un emulador con API 31.

### F13 · Si el día saltado queda por delante de hoy, la notificación de la mañana puede repetirse varias veces.
`data/MorningSettings.kt:31` · gravedad baja · esfuerzo pequeño

- Qué pasa: `lastDay` es el mayor entre el día avisado y el día saltado, y `morningDue` lo compara con `==` hoy (MorningText.kt:45). Si el saltado es mañana, `markSent(hoy)` no cambia el máximo y la comprobación sigue diciendo que toca. La red de seguridad de RefreshWorker avisa entonces en cada refresco durante las 2 h de margen.
- Arreglo propuesto: Comparar hoy con las dos fechas por separado (`hoy == avisado || hoy == saltado`) en vez de con el máximo.
- **Corrección de la verificación (manda):** Comparar por separado el día del último aviso y el día que se salta vale, pero hay que cambiar también `morningDue`, que hoy recibe un solo día, y añadir un test con la fecha guardada en el futuro.

### F14 · Si se apaga el canal «Parte de la mañana» en Android, la app cree que ha avisado y Ajustes no lo dice.
`refresh/MorningNotifier.kt:33` · gravedad baja · esfuerzo pequeño

- Qué pasa: `canPost` solo mira `areNotificationsEnabled()`, que es de la app entera. Con el canal bloqueado, `notify` no enseña nada, `post` devuelve true y el día se marca como avisado. Ajustes usa otra comprobación, el permiso (MainActivity.kt:182), que además en Android 12 siempre da true aunque las notificaciones estén apagadas.
- Arreglo propuesto: Una sola función que mire las notificaciones de la app y la importancia del canal (`IMPORTANCE_NONE`), usada al publicar y en Ajustes. El texto y el botón para abrir los ajustes ya existen (`morning_denied`).
- **Corrección de la verificación (manda):** El canal se crea al publicar la primera vez, así que si todavía no existe hay que darlo por bueno. Solo se considera apagado si existe y su importancia es ninguna.

### F8 · Tras un fallo de la IA, pegar la clave buena o cambiar de proveedor no quita la espera de 25 minutos.
`refresh/ReportRepository.kt:183` · gravedad media · esfuerzo pequeño

- Qué pasa: `val waiting = status?.failure != null && now - status.at < RETRY_AFTER_S` no mira de qué proveedor fue el fallo ni si la clave ha cambiado. Al guardar una clave, `MainViewModel.changeKey` no limpia el estado. Además `AiSettings.setStatus` (línea 147) apunta como culpable a `providerState.value`, el proveedor elegido al terminar, no el que se llamó.
- Arreglo propuesto: Aplicar la espera solo si el fallo es del proveedor actual, borrar el último estado al guardar una clave y pasar el proveedor llamado a `setStatus`.
- **Corrección de la verificación (manda):** No basta con guardar el estado con fallo vacío, porque eso se pinta como «funciona» sin haber probado nada. Hace falta borrar el estado del todo al guardar, al quitar la clave y al cambiar de proveedor, y pedir el parte justo después de guardar la clave. Además, el resultado de una llamada hay que apuntarlo al proveedor con el que se hizo, no al que esté elegido cuando termina.

### F10 · Una llamada automática a la IA cortada desde fuera no se cuenta, aunque el proveedor pueda cobrarla, y se repite en el siguiente refresco.
`refresh/ReportRepository.kt:199` · gravedad baja · esfuerzo pequeño

- Qué pasa: En `call()`, `catch (e: CancellationException) { throw e }` no apunta el intento ni el estado. En `askCall()` (143-145) sí se hace, con el comentario «cancelar no devuelve el intento». El corte de verdad ocurre: MorningWorker.kt:86 envuelve la petición en `withTimeoutOrNull(reportTimeoutMs)`, y WorkManager puede parar el trabajo.
- Arreglo propuesto: En esa rama, `settings.recordAttempt(scope, now)` antes de relanzar, igual que en `askCall`.

### F11 · Mientras llega el cuerpo de la respuesta de la IA, cancelar no corta la descarga.
`data/ai/AiModels.kt:67` · gravedad baja · esfuerzo pequeño

- Qué pasa: `awaitResponse` solo es cancelable hasta que llegan las cabeceras. Después `it.body?.string()` bloquea el hilo. Si la respuesta llega cuando ya se ha cancelado, `cont.resume(response)` (línea 90) la deja sin cerrar. El resto de la app ya usa un `OkHttpClient.fetch` cancelable del todo (HttpCall.kt, 024). El límite lo pone el tope total de la llamada, 40 s.
- Arreglo propuesto: Hacer `postJson` con el mismo `fetch` de HttpCall.kt, que lee el cuerpo dentro del callback y cierra siempre la respuesta.
- **Corrección de la verificación (manda):** Al pasar a `HttpCall.fetch` hay que mantener la traducción de fallos (tiempo agotado y sin conexión por separado). Ojo, `AiException` hereda de IOException, así que si se capturan todas las IOException se taparían los fallos de clave o de saldo que lanza `mapError`.

### F17 · Cuando se llega al tope de gasto que uno mismo pone en Claude, la app dice que el proveedor ha fallado.
`data/ai/AiModels.kt:121` · gravedad baja · esfuerzo pequeño

- Qué pasa: La documentación de errores de Anthropic dice que al alcanzar el límite de gasto puesto por la organización o el espacio de trabajo la API devuelve 400 `invalid_request_error`, no 402. Aquí un 400 acaba en `PROVIDER`, cuyo texto es «El proveedor ha fallado o ha cambiado su servicio». OpenAiWriter.kt:60-62 sí distingue su tope de gasto. El 402 (sin saldo) está bien tratado.
- Arreglo propuesto: En ClaudeWriter, si es un 400 cuyo mensaje habla de límite de uso o de gasto, devolver NO_CREDIT, y cambiar el texto a «sin saldo o con el tope de gasto alcanzado». Hay que ver el mensaje exacto antes de escribir la condición.
- **Corrección de la verificación (manda):** Reconocer el 400 por el mensaje de límite de uso, no tratar todos los 400 como falta de saldo, porque también son 400 las peticiones mal hechas. El texto tiene que decir «sin saldo o con el tope de gasto alcanzado», y son dos textos, el del parte y el de las preguntas. Tener en cuenta que el tope mensual del nivel de la cuenta llega como 429 sin tiempo de espera, y ese hoy se cuenta como «demasiadas llamadas».

### F15 · Si GitHub tarda en dar la huella del APK, la app sigue enseñando un error de fichero aunque no se bajó nada (pendiente del 024).
`update/Updater.kt:262` · gravedad baja · esfuerzo pequeño

- Qué pasa: `keptDownload` conserva el fallo si el `versionCode` es el mismo, sin mirar si ahora sí hay `sha256`. Entonces UpdateSection.kt:272 deja de enseñar «GitHub no da con qué comprobar…» y pasa al texto de fichero no válido, con «Volver a intentarlo», que en ese momento ya funciona. Está apuntado en la entrega del 024.
- Arreglo propuesto: En `keptDownload`, si el fallo es DIGEST y la versión nueva trae `sha256` cuando antes no, volver a `Idle`.

### F16 · Cada toque en «Instalar» deja otra copia del APK preparada en el sistema sin quitar la anterior.
`update/SessionApkInstaller.kt:39` · gravedad baja · esfuerzo pequeño

- Qué pasa: `installer.createSession(params)` no abandona las sesiones previas. En estado «Instalando» el botón sigue activo a propósito (UpdateSection.kt:266-268), así que cada toque copia el APK entero en una sesión nueva. Solo se abandona si hay una excepción. Relacionado: si el proceso murió con la ventana abierta y el usuario cancela, `installAborted()` (Updater.kt:232) no tiene el APK y enseña el error de «no ha podido instalarla». No probado en un móvil.
- Arreglo propuesto: Antes de crear, abandonar las de `installer.mySessions`. Si se cancela sin APK en memoria, volver a `Idle` y no a error.
- **Corrección de la verificación (manda):** Abandonar la sesión anterior sin más estropea la nueva, porque el sistema manda un aviso de «cancelada» que la app toma como de la sesión actual y devuelve la pantalla a «Instalar» con la ventana nueva abierta. Hay que recordar el número de la sesión en curso e ignorar los avisos de las demás. Para el caso del proceso muerto, volver al estado inicial al recibir la cancelación.

## Bloque 5 · Copia al cambiar de móvil y privacidad

### F19 · DECISIÓN: la copia de móvil a móvil puede llevarse los datos de la app aunque la copia de seguridad esté apagada.
`app/src/main/AndroidManifest.xml:18` · gravedad baja · esfuerzo pequeño

- Qué pasa: Solo hay `allowBackup="false"`, sin `dataExtractionRules`. La página de cambios de Android 12 dice que en móviles de algunos fabricantes eso apaga la copia en Google Drive pero no la transferencia directa entre dispositivos. La clave de la IA viajaría cifrada y no se podría leer en el móvil nuevo, porque la llave no sale del Keystore.
- Arreglo propuesto: Decidirlo y escribirlo. O un `dataExtractionRules` que excluya todo, o uno que deje pasar solo sitios y preferencias y excluya claves y cachés, contado en PRIVACY.md.
- **Corrección de la verificación (manda):** Decide quien mantiene. Si se quiere que nada salga del móvil, añadir `dataExtractionRules` excluyendo todo en `device-transfer`. Si se prefiere conservar los sitios al cambiar de móvil, dejarlo y contarlo en PRIVACY.md.

### PLAT-10 · Al cambiar de móvil, los datos de la app pueden viajar al nuevo aunque la copia esté apagada, y PRIVACY.md dice «Solo en tu móvil» (decisión)
`app/src/main/AndroidManifest.xml:18` · gravedad baja · esfuerzo pequeño

- Qué pasa: `android:allowBackup="false"` sin `dataExtractionRules`. La documentación oficial de Auto Backup dice que, para apps que apuntan a Android 12 o más, en móviles de algunos fabricantes eso apaga la copia en la nube pero no la transferencia directa de móvil a móvil. Si viaja, la clave de IA no se rompe (`KeyVault` captura el error y queda «Sin clave»), pero también viaja `battery_tip_seen` (`MainActivity.kt:222`) y el consejo de batería no vuelve a salir en el móvil nuevo. No he probado con el clonador de OPPO.
- Arreglo propuesto: Es decisión de Álvaro. Opción A, cerrarlo del todo con un `dataExtractionRules` que excluya todo en `cloud-backup` y `device-transfer`, y la política queda cierta. Opción B, dejar pasar solo `saved_places.json` y las preferencias (sin `ai` ni `battery_tip_seen`) y decirlo en PRIVACY.md y CLAUDE.md. Recomiendo B solo para móvil a móvil, porque conserva los sitios sin subir nada a la nube.
- **Corrección de la verificación (manda):** La opción B no se puede hacer como está escrita. Las reglas van por fichero, no por dato, y `battery_tip_seen` vive en `prefs.xml` con los contadores de llamadas (`WeatherApp.kt:117` y `MainActivity.kt:61`). Tendría que ser incluir solo `saved_places.json` y `morning.xml` en `device-transfer`, y excluirlo todo en `cloud-backup`.

### C8 · Al cambiar de móvil, algunos fabricantes pueden pasar los sitios guardados al nuevo aunque la app diga que no hace copias
`app/src/main/AndroidManifest.xml:18` · gravedad baja · esfuerzo pequeño

- Qué pasa: `android:allowBackup="false"` sin `dataExtractionRules`, y lint lo avisa (DataExtractionRules). La documentación oficial (developer.android.com/identity/data/autobackup) dice que, en apps para Android 12 o superior, en móviles de algunos fabricantes ese ajuste quita la copia en la nube pero no el traspaso directo entre móviles. PRIVACY.md no dice nada del traspaso.
- Arreglo propuesto: Es una decisión de quien mantiene. O se excluye todo con un `data_extraction_rules.xml` (secciones `cloud-backup` y `device-transfer`), o se deja pasar a propósito la lista de sitios, que es cómodo, excluyendo la clave de IA y contándolo en PRIVACY.md. La documentación no aclara si esas exclusiones valen también con `allowBackup="false"`, hay que probarlo.
- **Corrección de la verificación (manda):** La documentación de Android 12 dice que para poner reglas al traspaso hay que usar el formato nuevo, así que el `data_extraction_rules.xml` con las secciones `cloud-backup` y `device-transfer` es el camino correcto. Si la sección `device-transfer` falta, ese modo queda abierto del todo, así que hay que escribirla. Sigue sin estar escrito qué pasa al combinarlo con `allowBackup="false"`.

### F20 · DECISIÓN: PRIVACY.md no cuenta tres cosas que la app sí hace.
`PRIVACY.md:1` · gravedad baja · esfuerzo pequeño

- Qué pasa: Faltan tres cosas. Primera, el último intento de la IA (hora, resultado y proveedor) y los tokens del mes, que guarda AiSettings.kt:121-155. Segunda, que la posición se obtiene con los servicios de Google Play (LocationSource.kt:25). Tercera, que el APK bajado se borra la siguiente vez que se abre la app, no en el momento de instalar (Updater.kt:251-254). La lista de «No se toca» de CLAUDE.md tiene los mismos huecos en los tokens y el último intento.
- Arreglo propuesto: Añadir tres frases a PRIVACY.md y completar la lista de CLAUDE.md, con el visto bueno de quien mantiene.

## Bloque 6 · Limpieza y compilación

### PLAT-07 · La app publicada lleva Material 3 en versión candidata, y la definitiva ya ha salido
`gradle/libs.versions.toml:5` · gravedad baja · esfuerzo pequeño

- Qué pasa: `material3 = "1.5.0-rc01"` fijada por encima de la BOM `2026.09.00`. En Google Maven, 1.5.0 es estable desde el 18-11-2026 y la BOM 2026.12.00 ya la trae (con ui 1.13.1). Los cambios grandes de 1.5.0 en las hojas (`PartiallyExpanded` ya no se quita solo) no afectan a las hojas que piden `skipPartiallyExpanded = true`.
- Arreglo propuesto: BOM 2026.12.00 y quitar la versión fijada de material3, para que mande la BOM. Pasar el `check` y mirar a mano hojas, barra superior de Ajustes y selector de hora. Regenerar el perfil de arranque en el emulador.
- **Corrección de la verificación (manda):** El paso más seguro es más pequeño que el propuesto. Material 3 1.5.0 solo pide Compose 1.12.0, y la app ya lleva 1.12.1, así que basta con cambiar `1.5.0-rc01` por `1.5.0`. La BOM 2026.12.00 sube todo Compose a 1.13.1, y eso va aparte, con su `check`, repaso a mano y perfil de arranque nuevo.

### PLAT-08 · OkHttp se ha quedado en la rama 4, sin versiones nuevas desde 2023, y la actual es la 5.5.1
`gradle/libs.versions.toml:12` · gravedad baja · esfuerzo medio

- Qué pasa: `okhttp = "4.12.0"`. La estable en Maven Central es 5.5.1 (22-10-2026). No he encontrado un aviso oficial de fin de soporte de la 4 ni un fallo de seguridad con nombre en la 4.12.0, así que no urge. Ganancia real, conexiones más rápidas en redes con IPv6 malo (Happy Eyeballs) y arreglos de cancelación y de nombres de host raros. La 5.5.1 bloquea unos certificados comprometidos, algo que en Android con Google Play ya llega solo. El código no usa nada interno de OkHttp. Lo toca `HttpCall.kt`, los clientes y 11 ficheros de test con `okhttp3.mockwebserver`, un artefacto que se sigue publicando aunque esté obsoleto.
- Arreglo propuesto: Subir okhttp y mockwebserver juntos a 5.5.1 en un commit aparte, después de AGP y Kotlin. Probar en el emulador AEMET (caché en disco), Open-Meteo, bajada del APK y una llamada de IA con R8 (`installPerf`). Revisar versión en `ui/Licenses.kt` si aparece.
- **Corrección de la verificación (manda):** Subir ya a 4.12.1 (okhttp y mockwebserver), un cambio de una línea sin riesgo. La 5.5.1 queda como mejora opcional y aparte. `Licenses.kt` no lleva números de versión, no hay que tocarlo.

### C13 · Tres almacenes de datos son la misma clase copiada, y a una copia le falta un arreglo
`data/ReportStore.kt:52` · gravedad baja · esfuerzo pequeño

- Qué pasa: `SnapshotStore`, `ReliabilityStore` y `ReportStore` tienen el mismo `state`, `read`, `write` y `readFromDisk`, y solo cambian el tipo y el valor vacío. El arreglo del 024 («Disco y memoria a la vez, aunque se cancele») hubo que copiarlo en cada uno, y `ReportStore.clear()` se quedó sin él. Ese `clear()` solo lo llaman las pruebas (ReportStoreTest.kt:80, 84 y 105).
- Arreglo propuesto: Un `JsonFileStore<T>(file, serializer, empty, io)` común y tres clases de una línea. `SavedPlacesStore` se queda aparte porque tiene su propia regla de apartar la copia ilegible. Borrar `clear()`.
- **Corrección de la verificación (manda):** El dato de que `clear()` solo se usa en ReportStoreTest es falso. También lo usa ReportRepositoryTest.kt en las líneas 165, 170, 176, 331 y 335. Si se borra, esas pruebas tienen que crear un almacén nuevo o borrar el fichero. Además `ReportStore` guarda «leído y sin parte» como un caso distinto de «sin leer» (la clase `Loaded`), y la clase común tiene que conservarlo o volvería a leer el disco cada vez que no hay parte.

### C15 · El nombre del APK depende de una pieza interna de Android que puede cambiar, y ya existe la pública
`app/build.gradle.kts:135` · gravedad baja · esfuerzo pequeño

- Qué pasa: `(output as? VariantOutputImpl)?.outputFileName?.set(…)` usa la clase interna `com.android.build.api.variant.impl.VariantOutputImpl` (importada en la línea 1). Con `as?`, si un día deja de encajar no da error y el APK sale con el nombre de fábrica. He mirado el jar de gradle-api 9.5.1 y la interfaz pública `VariantOutput` ya tiene `getOutputFileName()`, que devuelve un `Property` (marcada como Incubating).
- Arreglo propuesto: `output.outputFileName.set(AppVersion.apkName(…))` y quitar el import.

### C16 · No se guarda el fichero que hace falta para entender un fallo de la versión publicada
`.github/workflows/beta.yml:148` · gravedad baja · esfuerzo pequeño

- Qué pasa: R8 cambia los nombres del código en la release y deja la traducción en `app/build/outputs/mapping/release/mapping.txt`. El paso «Publicar la beta» solo sube el APK y la máquina de GitHub se borra, así que ese fichero se pierde.
- Arreglo propuesto: Subirlo con `actions/upload-artifact` (caduca) o como adjunto `mapping-X.Y.Z-N.txt`. No molesta al actualizador ni a la estable, porque `parseApkName` (update/Releases.kt) exige `tiempo-X.Y.Z-N.apk` y `estable.yml` baja solo `tiempo-*.apk`.
- **Corrección de la verificación (manda):** Dos detalles. El fichero pesa unos 52 MB (el de la última release local), así que hay que comprimirlo antes de subirlo. Y con `upload-artifact` caduca, mientras que la estable es una beta que la gente usa durante meses, así que es mejor adjuntarlo a la release de la beta como `mapping-X.Y.Z-N.txt.gz`. No estorba a nada, porque `publicar.sh` cuenta solo los `.apk`, `estable.yml` y `descarga.yml` buscan `tiempo-…apk` y `parseApkName` pide el nombre exacto.

### C17 · La app publicada lleva una versión candidata de Material 3 y nadie avisa de las actualizaciones
`gradle/libs.versions.toml:5` · gravedad baja · esfuerzo medio

- Qué pasa: `material3 = "1.5.0-rc01"` y el lint guardado del 6 de diciembre ya da por publicada la 1.5.0 final. También avisa de AGP 9.5.3, Compose BOM 2026.12.00, OkHttp 5.5.1 (aquí 4.12.0), Kotlin 2.5.0 y Robolectric 4.18.1. La compilación avisa además de `rememberModalBottomSheetState` obsoleto en 8 sitios y de `createComposeRule` antiguo en unos 20 ficheros de test. En `.github` no hay `dependabot.yml`.
- Arreglo propuesto: Subir ya a la 1.5.0 final junto con el BOM. Lo demás en una tanda aparte, con OkHttp 5 y Kotlin 2.5 cada uno en su commit. Añadir `dependabot.yml` mensual para Gradle y para las acciones, que van fijadas por hash.
- **Corrección de la verificación (manda):** El arreglo vale. Añadir activar en GitHub el envío automático de dependencias de Gradle, que es lo que hace que lleguen los avisos de seguridad de OkHttp y compañía (`dependabot.yml` solo propone versiones nuevas). Tras subir el BOM, mirar si ya trae la 1.5.0 y quitar entonces la versión fijada a mano.

### C18 · En cada cambio de la app, GitHub pasa dos veces la misma comprobación
`.github/workflows/beta.yml:31` · gravedad baja · esfuerzo pequeño

- Qué pasa: El trabajo `check` de `beta.yml` ejecuta la misma orden que `check.yml` (`:buildSrc:test lintDebug testDebugUnitTest`), y los dos saltan con cada push a `main` que toca la app.
- Arreglo propuesto: Hacer `check.yml` reutilizable (`workflow_call`) y que `beta.yml` lo llame, con las mismas rutas excluidas en el push a `main` de `check.yml`. También se quita la orden repetida, que hoy hay que mantener en dos sitios.
- **Corrección de la verificación (manda):** Tal como está propuesto puede dejar una versión sin su beta. `check.yml` lleva `concurrency: check-<rama>` con `cancel-in-progress: true`, y llamado desde `beta.yml` estaría en la misma rama. Un push de documentos justo después de fusionar código cancelaría el check de la beta. No es teoría, el 30-11-2026 el check de la fusión del 026 se canceló así 45 segundos después, y la beta salió porque tiene el suyo propio. Hay que cambiar el grupo a `check-${{ github.workflow }}-${{ github.ref }}` (dentro del llamado, `github.workflow` es el nombre del que llama, según la documentación de GitHub). De paso la beta gana los informes cuando falla.

### C19 · Quedan trozos de código que no usa nadie
`ui/theme/Type.kt:37` · gravedad baja · esfuerzo pequeño

- Qué pasa: Buscados uno a uno en `main`, `debug` y `test`. Sin ningún uso quedan `OnSky.Shade`, `RainText`, `Cold` y `Warm` (Type.kt:37, 40-42), `UpdateConfig.LICENSE_URL` (UpdateConfig.kt:20), `litFraction` (MoonRenderer.kt:134) y `GlassTone.DEEP` (Glass.kt:54). `GlassTone.DARK` solo se nombra en un comentario. `dayScene` (domain/Scene.kt:41) solo la usan sus propias pruebas.
- Arreglo propuesto: Borrarlos, y con `dayScene` sus pruebas de SceneOfTest. No tocar los contrastes de PhotoLooks y ScreenLooks, que los generan los scripts, ni `ratioAt`, que usa TextLevelsTest.
- **Corrección de la verificación (manda):** `GlassTone.DARK` tampoco pinta nada (solo lo nombra el comentario de Color.kt:16), así que puede irse con los demás corrigiendo ese comentario. `GlassTone.CLEAR` sí se usa y se queda.

### C20 · La demo entra a la fuerza en el almacén de la app y obliga a mantener una regla de compilación
`app/src/debug/java/com/trastealabs/tiempo/demo/DemoReceiver.kt:129` · gravedad baja · esfuerzo pequeño

- Qué pasa: `WeatherRepository::class.java.getDeclaredField("store")` lee por reflexión un campo privado (WeatherRepository.kt:86), y por eso existe `app/proguard-perf.pro` con su regla `-keepclassmembers`.
- Arreglo propuesto: `internal val store` en WeatherRepository con `@VisibleForTesting`, ya que la demo es del mismo módulo, y borrar la reflexión y la regla.
- **Corrección de la verificación (manda):** Quitar también la línea `proguardFile("proguard-perf.pro")` de app/build.gradle.kts y el fichero, y comprobar el widget de la demo una vez con `installPerf`, que es donde se vería si R8 molesta.

### C22 · La prueba guardiana de las hojas dice seis y comprueba cinco
`app/src/test/java/com/trastealabs/tiempo/ui/D24GuardTest.kt:116` · gravedad baja · esfuerzo pequeño

- Qué pasa: La lista de `las seis hojas son ModalBottomSheet opacos` tiene HourlySheet, DaysSheet, WarningSheet, DeleteSheet y DayWindow, y falta AskSheet.kt, que hoy cumple (`containerColor = CristalColors.SheetSurface`, línea 124). Otras pruebas del fichero buscan nombres que ya no existen en el código (`ContactLight`, `followMoves`, `DarkGlass`, `CollapsingTitle`).
- Arreglo propuesto: Añadir AskSheet.kt a la lista. Quitar las búsquedas de nombres muertos y dejar las que vigilan una regla viva (`RenderEffect`, `.glass(`, `.shadow(`, curvas a mano).
- **Corrección de la verificación (manda):** Solo añadir AskSheet.kt. No quitar las búsquedas de `ContactLight`, `followMoves`, `DarkGlass` y `CollapsingTitle`. El fichero dice en su cabecera que está para eso, «lo que se quita no vuelve», así que es normal que esos nombres ya no existan en el código.

### C24 · Hay repeticiones pequeñas y comentarios que ya no son verdad
`ui/MainScreen.kt:646` · gravedad baja · esfuerzo pequeño

- Qué pasa: Un comentario de «Ajustes» quedó suelto encima de otro (MainScreen.kt:646) y las líneas 245 a 397 llevan varios niveles sin sangrar. WeatherWidget.kt:15 dice «tres tamaños» y son cuatro. DayWindow.kt:106 dice que «su cielo se para» y ya no se mueve. `OPEN_METEO_URL` está en MainScreen.kt:675 y SettingsScreen.kt:609, el nombre de cada proveedor de IA dos veces en AiSection.kt (102 y 328), el dorado `Gold` (AiSection.kt:98) es el mismo `OnSky.Temperature`, y el formato `HH:mm` se declara en nueve ficheros de `domain/` aunque existe `clockAt`.
- Arreglo propuesto: Una pasada de limpieza corta. `OPEN_METEO_URL` en un solo sitio, usar `providerName` en el selector, `OnSky.Temperature` en el cursor y `clockAt` en `domain/`. Corregir los tres comentarios.
- **Corrección de la verificación (manda):** Faltan dos copias. `Gold` está también en PlaceSearchUi.kt:64, y el nombre del proveedor sale tres veces, no dos, porque AskSheet.kt:188 tiene su propio `providerName` igual al de AiSection.kt:102. Dejar uno solo, sin `private`, y usarlo en los tres sitios. La sangría de MainScreen, en un commit aparte para que no tape otros cambios.
