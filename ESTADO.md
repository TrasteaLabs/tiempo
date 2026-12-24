# Estado del proyecto

Actualizado: 2026-12-24. Proyecto al día con Becario 1.0 y Cristal 1.6 (`.claude/becario.json` 1.0.2). `check`: `./gradlew :buildSrc:test lintDebug testDebugUnitTest` (1795 tests, verde). Estable 1.1.0 publicada el 30-11-2026 (= beta 64). La 1.2.0 está en betas y reúne los encargos 029, 030 y 031, ya terminados.

## Encargo en curso
031-widget-icono-ajustes · fase: entregado

Entrega en `docs/encargos/031-widget-icono-ajustes/entrega.md`: widget, icono, Sitios, Ajustes, hojas y tablet. Era el último de los tres aprobados por Álvaro el 23-12-2026.
Después, en cola: 027, elegir el sitio de cada widget (decidido por Álvaro el 29-11; al retomarlo se le preguntan sus dos decisiones que faltan, que son si se refrescan en segundo plano los sitios guardados y si se guarda el sitio de cada widget, que cambia la lista de datos de la privacidad); 028, publicar en Play Store.

Anteriores: 030-principal, 029-fiabilidad y 026-fondo-widgets, cada uno con su `entrega.md`.

Más atrás: 025-widgets (`docs/encargos/025-widgets/entrega.md`); 024-revision-completa (`docs/encargos/024-revision-completa/entrega.md`); 023-registro-google (`docs/encargos/023-registro-google/entrega.md`); 022 (`docs/encargos/022-tiempo-publicada/entrega.md`).

## Qué hay hecho
- Repo público `TrasteaLabs/tiempo` (remoto `origin`), con historial limpio desde «Tiempo 1.0.0: primera versión pública». El repo privado de antes está archivado en GitHub y copiado en `../WeatherApp-privado.git` (con las etiquetas `antes-011` … `antes-021` y los encargos 001–020).
- GitHub Actions: `check.yml` (cada push a una rama y cada pull request; en `main` lo llama `beta.yml`, y guarda lo de Robolectric entre ejecuciones), `beta.yml` (cada cambio de la app en `main` → «prerelease» `vX.Y.Z-beta.N` firmada, huella comprobada contra `firma.sha256`, con la traducción de R8 guardada) y `estable.yml` (etiqueta `vX.Y.Z` → publica el mismo APK de la beta). La estable la pone `sh tools/publicar.sh estable`, solo cuando Álvaro lo pide.
- Releases: estable 1.0.0 (= beta 6); 1.0.1 solo en betas; estable 1.1.0 (= beta 64, 30-11-2026), con los encargos 023–026.
- La app: `com.trastealabs.tiempo` (dev: `.dev`), actualizador desde Releases (con interruptor de betas), Acerca de con atribuciones, licencias y el correo `hola@trastealabs.com`; tiempo de donde estoy y sitios guardados (Open-Meteo), avisos de AEMET, fiabilidad, aire y polen, parte opcional con IA, widgets 4×1, 4×2 y 4×3 con próximos días (el 2×1 y el 3×1, encogiéndolos).
- Ajustes del repo: avisos privados de seguridad, detección de secretos con bloqueo al subir, alertas de dependencias, Actions de solo lectura y con acciones fijadas por hash, aprobación para forks, `main` y `v*` protegidas.
- Plantilla para las demás apps: `docs/plantilla-publicacion.md` (y una fila en `plugins/becario/manual/propuestas.md`).

## Del usuario
- [oppo] Mira el widget al sol y de noche, y el icono nuevo en tu escritorio, ¿te gustan? · Sí / Hay algo que cambiar · 031 · 2026-12-24
- [oppo] Mira la beta nueva un par de días, de día y de noche, ¿te gusta cómo queda la principal? · Sí / Hay algo que cambiar · 030 · 2026-12-24
- [oppo] Usa la beta 1.2.0 unos días, ¿se refresca bien el widget y llega el parte de la mañana? · Sí / No, veo algo raro · 029 · 2026-12-23
- [sofá] Decidido que sí (2026-12-24): falta pulsar «Automatic dependency submission» → «Enabled» en https://github.com/TrasteaLabs/tiempo/settings/security_analysis, que pide tu sesión de GitHub · Hecho / Lo hace Claude con la sesión iniciada · recomiendo Hecho · 029 · 2026-12-24

## Pendiente
- Del 031: medir en el OPPO por cable el arranque con el perfil nuevo (`sh tools/bench.sh arranque <etiqueta> app`, y con `sinperfil`).
- Dependabot (029) ha abierto sus dos primeras propuestas, https://github.com/TrasteaLabs/tiempo/pull/1 (acciones) y https://github.com/TrasteaLabs/tiempo/pull/2 (14 librerías). Sin fusionar: la segunda puede traer versiones que el plan del 029 dejó fuera (Compose, OkHttp 5, Kotlin, AGP); toca mirarlas ahora, con el 031 terminado.
- Del 030: cuatro detalles menores, en su entrega (nieve muy floja, gotas tras «Para de llover», foco del lector bajo la barra, día sin horas).
- Del 029: la alarma de respaldo cuenta desde cada arranque del proceso y no desde el último dato (peor caso ~77 min con ColorOS; ya pasaba). Solo en tests: Android 12, el traspaso entre móviles y los topes de gasto de Claude.
- Del 025, para más adelante: letra grande del sistema en el widget (escalar roles hasta 1,3) y borrar el AVD `Tiempo025`.
- Del 024: `saved_places.json.roto` aprobado por Álvaro el 29-11 (ya en `CLAUDE.md` y `PRIVACY.md`). Para más adelante, lo de su entrega (desenfoque fuera del hilo principal). Retoques del 29-11: tarjetas de noche y tormenta con el cristal de Ajustes (`FROST_BELOW` en `Glass.kt`, Álvaro las ve bien en la beta 44) y `MainViewModelTest` sin carreras (almacenes con dispatcher inyectable).
- Play Protect (023): cuenta personal de Play Console «Trastea Labs» creada el 27-11-2026, declarada no comerciante; identidad y teléfono verificados. `com.trastealabs.tiempo` **registrado** el 27-11-2026 con la huella de `firma.sha256` (paquete «Registrada», clave «Verificado»), sin prueba de propiedad: no hizo falta `adi-registration.properties`. Primera prueba en el OPPO el 27-11-2026 a las 20:01, a las pocas horas del registro (APK de la beta 10 bajado con el navegador y reinstalado encima): **Play Protect sigue bloqueando**, mismo texto («Aplicación bloqueada para proteger tu dispositivo · Play Protect no conoce ninguna otra aplicación de este desarrollador. Puede que no sea segura.», con «Instalar de todas formas»). Siguiente: encargo 028, publicar en Play Store (Play para las apps publicadas allí, GitHub para las demás). Mientras, el README explica el «Instalar de todas formas».
- Del 022 (para más adelante): el aviso «ColorOS cierra las apps…» sale también en móviles que no son OPPO; «Hay una beta nueva: 1.0.0» no dice el número si la instalada se llama igual; valorar «releases inmutables» de GitHub.
- Del 020: los tests que fallaban a ratos: `WidgetMatchesAppTest` era la zona (arreglado en el 022); `MainViewModelTest` y `MoonIconTest` no han fallado en GitHub.
- Del 019: tira de `DeleteSheet` sin medir.
- Abiertos menores del 018 y 017 (sin probar a mano): girar con la hoja abierta y tocar la notificación; «He cortado lo pegado…» al teclear el 201.º; demo con lunas de noche en escenas de día; captura del 4×2 con pocas horas.
- Si la notificación de la mañana llega algún día más de 30 min tarde: pasar a `setAlarmClock`.
- Para más adelante: Navigation 3 en lugar de `ScreenHost`; `targetSdk` 37 con pruebas de ColorOS; fase 3 del parte; si llega Play Store, los permisos `REQUEST_INSTALL_PACKAGES`, `USE_EXACT_ALARM` y `ACCESS_BACKGROUND_LOCATION` y dejar fuera el actualizador.

## Decisiones que siguen vigentes
- Publicar: betas automáticas desde `main`; la estable es el mismo fichero que una beta, nunca se recompila. Publicada una estable, un encargo sube el segundo número y un retoque el tercero (`version.properties`); si no, `beta.yml` falla.
- Tests con zona UTC e idioma inglés fijos, igual en el PC que en GitHub.
- Texto (019): niveles medidos por superficie en `Type.kt` (`OnSky` 100 %, `OnScreen` 85 %, `OnSheet` 78/62 %), `tools/medir_niveles.py` y `TextLevelsTest`.
- Previsión de Open-Meteo; de AEMET solo avisos, sin clave. Nombre del sitio con GeoNames dentro de la APK.
- Refresco: worker de 30 min + alarma de respaldo, sin repetir si el dato tiene menos de 10 min (029); el widget nunca descarga. El actualizador es la única otra descarga, y solo al abrir la app o cuando se pide.
- Cielo: 14 fotos del 009 en la app; escena quieta. Widget pintado con `WidgetPainter` sobre un fondo de color por escena (026, sin foto).
- Medidas: rápidas (una pasada) salvo que se note algo; `tools/framestats.py --slow`; apuntar siempre `renderFrameRate` y Hz.
