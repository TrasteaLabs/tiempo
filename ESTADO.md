# Estado del proyecto

Actualizado: 2026-11-30. Proyecto al día con Becario 1.0 y Cristal 1.6 (`.claude/becario.json` 1.0.2). `check`: `./gradlew :buildSrc:test lintDebug testDebugUnitTest` (unos 1640 tests de la app, verde; también en GitHub). Estable 1.1.0 publicada el 30-11-2026 (= beta 64). El siguiente cambio sube `versionName`: un encargo a 1.2.0, un retoque a 1.1.1.

## Encargo en curso
Ninguno. **En pausa por decisión de Álvaro (30-11-2026): no se hacen cambios hasta que la gente pruebe la 1.1.0 y le cuente cosas.** No empezar nada sin que lo pida él.
Cuando se retome, en cola: 027, elegir el sitio de cada widget (decidido por Álvaro el 29-11; sus dos decisiones que faltan, en «Del usuario»); 028, publicar en Play Store.

Último entregado: 026-fondo-widgets (`docs/encargos/026-fondo-widgets/entrega.md`): los widgets llevan un fondo de color por tipo de tiempo (`widget/WidgetBackdrop.kt`), sin foto ni velo, con texto oscuro en nublado, niebla y nieve; solo el despejado de noche tiene fondo propio.

Anteriores: 025-widgets (`docs/encargos/025-widgets/entrega.md`); 024-revision-completa (`docs/encargos/024-revision-completa/entrega.md`); 023-registro-google (`docs/encargos/023-registro-google/entrega.md`); 022 (`docs/encargos/022-tiempo-publicada/entrega.md`).

## Qué hay hecho
- Repo público `TrasteaLabs/tiempo` (remoto `origin`), con historial limpio desde «Tiempo 1.0.0: primera versión pública». El repo privado de antes está archivado en GitHub y copiado en `../WeatherApp-privado.git` (con las etiquetas `antes-011` … `antes-021` y los encargos 001–020).
- GitHub Actions: `check.yml` (cada push y pull request), `beta.yml` (cada cambio de la app en `main` → «prerelease» `vX.Y.Z-beta.N` firmada, huella comprobada contra `firma.sha256`) y `estable.yml` (etiqueta `vX.Y.Z` → publica el mismo APK de la beta). La estable la pone `sh tools/publicar.sh estable`, solo cuando Álvaro lo pide.
- Releases: estable 1.0.0 (= beta 6); 1.0.1 solo en betas; estable 1.1.0 (= beta 64, 30-11-2026), con los encargos 023–026.
- La app: `com.trastealabs.tiempo` (dev: `.dev`), actualizador desde Releases (con interruptor de betas), Acerca de con atribuciones, licencias y el correo `hola@trastealabs.com`; tiempo de donde estoy y sitios guardados (Open-Meteo), avisos de AEMET, fiabilidad, aire y polen, parte opcional con IA, widgets 4×1, 4×2 y 4×3 con próximos días (el 2×1 y el 3×1, encogiéndolos).
- Ajustes del repo: avisos privados de seguridad, detección de secretos con bloqueo al subir, alertas de dependencias, Actions de solo lectura y con acciones fijadas por hash, aprobación para forks, `main` y `v*` protegidas.
- Plantilla para las demás apps: `docs/plantilla-publicacion.md` (y una fila en `plugins/becario/manual/propuestas.md`).

## Del usuario
- [oppo] Mira unos días los widgets de la beta en el Oppo, con el tiempo que haga (colores, esquinas sobre tu fondo y el 2×1), y dime si alguna escena no te convence · Todas bien / Alguna no · 026 · 2026-11-30
- [oppo] En el Oppo, prueba los tres widgets (sobre todo el 4×3), sus vistas previas al añadirlos y que se repintan al cambiar la hora o el huso · 025 · 2026-11-30
- [oppo] En el Oppo, mira el widget sin red (que no se quede gris), el gesto de atrás y «Quitar animaciones» en Ajustes, y si el desenfoque de Ajustes se nota al arrancar · 024 · 2026-11-29
- [oppo] Pon en la Tiempo nueva tus sitios y tu clave de inteligencia artificial, y activa «Recibir versiones beta» en los móviles de la familia · 022 · 2026-11-27
- [oppo] Cuando veas bien la Tiempo nueva, desinstala la antigua (si no lo has hecho ya) · 022 · 2026-11-27
- [oppo] Vuelve a instalar la beta en el Oppo y mira si Play Protect aún la bloquea. Si la bloquea, toca enviar la apelación de `docs/encargos/023-registro-google/apelacion.md` · 023 · 2026-11-27
- [sofá] Para el 027 (elegir el sitio de cada widget), ¿se refrescan en segundo plano los sitios guardados y se guarda el sitio de cada widget? Lo segundo cambia la lista de datos de la privacidad · Sí a los dos / Verlo al retomar · recomiendo Verlo al retomar · 027 · 2026-11-29

## Pendiente
- Del 025, para más adelante: letra grande del sistema en el widget (escalar roles hasta 1,3) y borrar el AVD `Tiempo025`.
- Del 024: `saved_places.json.roto` aprobado por Álvaro el 29-11 (ya en `CLAUDE.md` y `PRIVACY.md`). Para más adelante, lo de su entrega (desenfoque fuera del hilo principal, ancho máximo en tableta). Retoques del 29-11: tarjetas de noche y tormenta con el cristal de Ajustes (`FROST_BELOW` en `Glass.kt`, Álvaro las ve bien en la beta 44) y `MainViewModelTest` sin carreras (almacenes con dispatcher inyectable). Queda `C:/Users/alvar/wa-024a`, vacía y bloqueada por otro proceso: borrarla tras reiniciar.
- Play Protect (023): cuenta personal de Play Console «Trastea Labs» creada el 27-11-2026, declarada no comerciante; identidad y teléfono verificados. `com.trastealabs.tiempo` **registrado** el 27-11-2026 con la huella de `firma.sha256` (paquete «Registrada», clave «Verificado»), sin prueba de propiedad: no hizo falta `adi-registration.properties`. Primera prueba en el OPPO el 27-11-2026 a las 20:01, a las pocas horas del registro (APK de la beta 10 bajado con el navegador y reinstalado encima): **Play Protect sigue bloqueando**, mismo texto («Aplicación bloqueada para proteger tu dispositivo · Play Protect no conoce ninguna otra aplicación de este desarrollador. Puede que no sea segura.», con «Instalar de todas formas»). La prueba que falta, en «Del usuario». Siguiente: encargo 028, publicar en Play Store (Play para las apps publicadas allí, GitHub para las demás). Mientras, el README explica el «Instalar de todas formas».
- Del 022 (para más adelante): el aviso «ColorOS cierra las apps…» sale también en móviles que no son OPPO; «Hay una beta nueva: 1.0.0» no dice el número si la instalada se llama igual; valorar «releases inmutables» de GitHub.
- Del 020: los tests que fallaban a ratos: `WidgetMatchesAppTest` era la zona (arreglado en el 022); `MainViewModelTest` y `MoonIconTest` no han fallado en GitHub.
- Del 019: franja del día a 196 dp fijos (a 200 % recorta), tira de `DeleteSheet` sin medir.
- Abiertos menores del 018 y 017 (sin probar a mano): girar con la hoja abierta y tocar la notificación; «He cortado lo pegado…» al teclear el 201.º; demo con lunas de noche en escenas de día; captura del 4×2 con pocas horas.
- Si la notificación de la mañana llega algún día más de 30 min tarde: pasar a `setAlarmClock`.
- Para más adelante: Navigation 3 en lugar de `ScreenHost`; `targetSdk` 37 con pruebas de ColorOS; fase 3 del parte; si llega Play Store, los permisos `REQUEST_INSTALL_PACKAGES`, `USE_EXACT_ALARM` y `ACCESS_BACKGROUND_LOCATION` y dejar fuera el actualizador.

## Decisiones que siguen vigentes
- Publicar: betas automáticas desde `main`; la estable es el mismo fichero que una beta, nunca se recompila. Publicada una estable, un encargo sube el segundo número y un retoque el tercero (`version.properties`); si no, `beta.yml` falla.
- Tests con zona UTC e idioma inglés fijos, igual en el PC que en GitHub.
- Texto (019): niveles medidos por superficie en `Type.kt` (`OnSky` 100 %, `OnScreen` 85 %, `OnSheet` 78/62 %), `tools/medir_niveles.py` y `TextLevelsTest`.
- Previsión de Open-Meteo; de AEMET solo avisos, sin clave. Nombre del sitio con GeoNames dentro de la APK.
- Refresco: worker de 30 min + alarma de respaldo; el widget nunca descarga. El actualizador es la única otra descarga, y solo al abrir la app o cuando se pide.
- Cielo: 14 fotos del 009 en la app; escena quieta. Widget pintado con `WidgetPainter` sobre un fondo de color por escena (026, sin foto).
- Medidas: rápidas (una pasada) salvo que se note algo; `tools/framestats.py --slow`; apuntar siempre `renderFrameRate` y Hz.
