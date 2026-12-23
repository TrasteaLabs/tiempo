# 029 · Que nunca se quede a medias

Aprobado: 2026-12-23 · Uso semanal al empezar: 53 %

Primero de tres encargos seguidos que salen de la auditoría del 23-12-2026 (029 fiabilidad, 030 pantalla principal, 031 widget, icono, Sitios y Ajustes). Van en la misma carpeta y en este orden, uno detrás de otro.

## Qué se quiere y por qué
Álvaro ha pedido un repaso de diseño, optimización y construcción «para mejorarla». Este encargo es la parte que no se ve en una captura y se nota cada día. Al terminar:
- Tocar el widget lleva siempre a «donde estoy», aunque la app estuviera en Ajustes, en Sitios o en un día.
- Con la ubicación apagada o sin permiso, abrir la app o deslizar actualiza el último sitio y lo dice.
- La previsión sale en cuanto llega. Si AEMET tarda o falla la previsión, no se pierde lo que sí ha llegado.
- Al abrir en frío se ve el cielo de verdad desde el primer momento, con su astro subiendo, y no un cielo nublado que se deshace.
- La app no descarga dos veces lo mismo ni carga 248.000 lugares para volver a poner el mismo nombre.

La auditoría ya está hecha y verificada. El detalle de cada punto (causa, línea, arreglo y la corrección de quien lo verificó, que manda) está en `hallazgos.md`, al lado de este plan. Esta construcción arregla esa lista, no vuelve a auditar.

## Qué no entra
- Cambios de aspecto. Son el 030 y el 031, y tocarlos aquí obliga a hacerlos dos veces.
- Navigation 3, Hilt, módulos de Gradle, partir `MainViewModel`, trocear `WidgetPainter` o `LightLayer`, pasar las frases de `domain/` a `strings.xml`. Se ha valorado y no compensa.
- Subir la BOM de Compose, OkHttp 5, Kotlin 2.5 o AGP. Solo entran los dos cambios de número del bloque 6.
- REN-07 (lluvia al desplazar) y REN-15 (peso del APK). Sin medida que lo pida.
- F21 (reintentar la búsqueda de versión sin red). La regla «una vez al día» se queda como está.
- Publicar la estable.

## Cómo se hace
Rutas bajo `app/src/main/java/com/trastealabs/tiempo/`.

**Refresco (`refresh/WeatherRepository.kt`).** Hoy `refreshLocked` busca posición, busca el nombre del sitio, pide la previsión y espera a AEMET (tope 30 s) antes de guardar nada. Pasa a ser así:
1. Posición. Si la redondeada coincide con la guardada, se reutiliza el sitio guardado y no se llama a `places.nearest`.
2. En cuanto responde Open-Meteo se guarda y se pinta, con los avisos que ya hubiera si son del mismo sitio y posición. Los avisos y el aire se añaden al llegar, en un segundo guardado.
3. Si Open-Meteo falla y AEMET responde, se guardan los avisos con su propia hora, solo si son del mismo sitio y posición. La previsión sigue contando como «sin conexión». Cambian a propósito dos tests de `WeatherRepositoryTest` (hacia las líneas 328 y 809).
4. `refresh/MorningWorker.kt:31` corta a los 25 s. Con lo anterior ya no pierde la previsión buena, y hay que probarlo con AEMET colgada.
5. En segundo plano se salta el refresco si el dato tiene menos de 10 a 12 min, nunca 20 (con 20 el dato pasaría de una hora en ColorOS). En `onStart`, si tiene menos de 2 a 5 min. Deslizar refresca siempre. El saltado no se apunta como bueno en `RefreshLog`.

**Sin ubicación.** `refreshHere(allowed = false)` y el fallo de posición con datos guardados refrescan el sitio guardado, igual que ya hace el segundo plano, y la pantalla lo dice en una línea corta («Ubicación apagada · tiempo de Madrid»). Sin Google Play Services, respaldo con `LocationManager` y un tope de tiempo a `lastKnown()`.

**Avisos en la costa (F7).** El filtro de zonas de AEMET usa la posición exacta, que vive solo en memoria mientras se filtra. No se guarda, no se registra y no sale del móvil. Lo que se guarda y lo que va a Open-Meteo sigue redondeado a 2 decimales. Álvaro lo sabe.

**Arranque (`ui/scene/SceneBackdrop.kt`, `ui/Intro.kt`).** Mientras el velo tapa no se pide foto. La primera foto con datos y sus efectos entran directos, sin el fundido de 1.200 ms, que se queda para los cambios de cielo de verdad. El velo no se levanta hasta que la foto está. Sin velo (sin animaciones, sin permiso, sin datos) todo queda como hoy. La niebla sale del hilo principal.

**Widget a «donde estoy» (C1).** Un aviso de un solo uso (`Channel`) que cierra Ajustes, Sitios, hojas y día. No un contador con `LaunchedEffect`, porque se repetiría en cada giro.

**Copia al cambiar de móvil (F19, PLAT-10, C8).** Decidido por Álvaro el 23-12-2026: al pasar las cosas de un móvil a otro viajan **solo** los sitios guardados (`saved_places.json`) y la hora del parte de la mañana (`morning.xml`). Se hace con `data_extraction_rules.xml`, con las dos secciones escritas. En `device-transfer` se incluyen esos dos ficheros y nada más, y en `cloud-backup` se excluye todo. `allowBackup` sigue en `false`. Hay que comprobar que no viajan las claves de la inteligencia artificial, el último sitio ni el registro. Se cuenta en `PRIVACY.md` y en la lista de `CLAUDE.md`.

**Versión.** `versionName` sube a 1.2.0 en el primer commit que toque la app. Los tres encargos comparten la 1.2.0 mientras no se publique la estable.

## Bloques
Construcción: Opus, esfuerzo **alto** (arreglos en código existente, segundo plano y muchos casos límite). Una sesión, en la carpeta principal.

1. **Refresco y ubicación** · normal · F1, REN-02, F3, F4, F6, F7, F9, F12, F18, y los dos fallos de espera de AEMET descritos arriba. Es el bloque con más riesgo, va primero.
2. **Arranque y escena** · normal · REN-03, REN-05, REN-04, REN-06, REN-08, REN-11, REN-13, REN-14, REN-16 y C12. En REN-16 hay que escalar el salto del relieve de la luna. En C12, dejar tres `r.next()` sueltos por estrella o cambian todas de sitio.
3. **Navegación y estado** · normal · C1, C4, C6, C7, PLAT-19, y que guardar o borrar un sitio con el almacenamiento lleno avise en vez de cerrar la app (`ui/MainViewModel.kt:488` y `:536`).
4. **Mañana, inteligencia artificial y actualizador** · normal · F5, F13, F14, F8, F10, F11, F17, F15 y F16. Al guardar una clave se pide el parte en ese momento.
5. **Copia al cambiar de móvil y privacidad** · normal, corto · F19 según la decisión, las tres frases que faltan en `PRIVACY.md` (F20) y la lista de datos de `CLAUDE.md`, que tienen que decir lo mismo.
6. **Limpieza y compilación** · rutinario · material3 `1.5.0-rc01` → `1.5.0`, OkHttp y mockwebserver `4.12.0` → `4.12.1`, C13, C15, C16, C17, C18, C19, C20, C22 y C24. Cada uno en su commit. De C18, solo si no puede dejar una versión sin su beta.

## Cómo se comprueba
- `check` en verde, con la salida pegada en la entrega.
- Tests nuevos, uno por fallo arreglado en los bloques 1, 3 y 4. Los que no pueden faltar:
  - La previsión se guarda antes de que conteste AEMET, y con AEMET colgada el parte de la mañana usa la recién bajada.
  - Open-Meteo caída y AEMET bien guarda los avisos con su hora, y no los guarda si el sitio es otro.
  - Misma posición no llama a `nearest`.
  - Trabajo y alarma seguidos descargan una vez, y el dato nunca pasa de una hora con los retrasos de ColorOS.
  - Sin permiso y con datos, deslizar refresca y lo dice.
  - Punto en la costa (inventado) dentro de la zona exacta y fuera con la redondeada.
  - El aviso del widget cierra todo una vez y girar no lo repite.
- En el emulador `PersonalOS` con «Tiempo dev»: abrir en frío con la escena de noche, de niebla y de sol (grabación de pantalla corta para ver el primer medio segundo), tocar el widget desde Ajustes, desde Sitios y desde un día, modo avión, ubicación apagada, girar en cada caso.
- La entrega dice qué queda «solo en tests» y qué hay que mirar en el OPPO.

## Ayudas externas
Ninguna.

## Trampas
- El PC anda justo de memoria con otros proyectos abiertos. El 23-12 el `check` local falló tres veces por eso («Recursos insuficientes en el sistema», `NoClassDefFound`, ficheros truncados), con fallos distintos cada vez, mientras GitHub daba verde el mismo código. Antes de creer un rojo, mirar la memoria libre. Con menos de 4 GB, `--max-workers=2` y tests por paquetes. No cerrar procesos de otros proyectos. Si aun así no hay forma, vale el verde de `check.yml` en una rama, y se dice en la entrega.
- El primer arranque sin fundido no puede dejar ver un fondo vacío. Mirarlo fotograma a fotograma.
- Los cambios de escena no pueden mover ni una estrella ni cambiar la luna. Comparar con `tools/comparar_capturas.py`.
- `adb` ve también el móvil de Álvaro y una tele. Siempre `adb -s emulator-<puerto>`, y `ANDROID_SERIAL` para `tools/medir.sh`.
- Nunca `connectedAndroidTest`, `pm clear` ni desinstalar. Un solo `gradlew` a la vez.
- Los flujos de `.github/` se prueban en una rama antes de fusionar.

## Del usuario
- Antes, nada.
- Después, usar la beta unos días. Si se ve algo raro en el refresco del widget, decirlo.
