# 025 · Widgets: revisión, rediseño, lluvia y próximos días

Aprobado: 2026-11-29 · Uso semanal al empezar: 12 % (límite de 5 h al 6 %)

## Qué se quiere y por qué
Álvaro quiere un recorrido completo de los widgets. En sus palabras: «el contenido que hay en ellos, el funcionamiento, pruebas de consistencia, de funcionamiento, de lectura, de que se lea bien todo lo que aparece, de que lo que aparezca aporte realmente valor, de coherencia, de diseño incluso. Todo […] Y propuestas nuevas incluso».

El widget es la cara de la app: se mira muchas más veces de las que se abre. Tiene que decir de un vistazo qué tiempo hace y hará, leerse bien sobre cualquier foto, no mentir sobre la edad del dato y decir lo mismo que la app con las mismas palabras.

En la conversación decidió:
- **Arreglar y rediseñar**: además de corregir fallos, se puede cambiar la composición de cada tamaño (qué va dónde, qué sobra) si la revisión lo justifica.
- **Lluvia en el widget**: hoy ningún tamaño dice si va a llover.
- **Próximos días**: poder ver los días siguientes en un widget.
- **El 2×1 lo decide la revisión**: si se lee bien y aporta, pasa a ofrecerse en el selector; si no, se quita.
- **Elegir el sitio** que enseña cada widget también lo quiere, pero va en el encargo siguiente (026): toca el segundo plano y los datos guardados, y junto a esto no cabe en una sesión.

Al terminar debe cumplirse:
- Cada tamaño se ha visto en todas sus situaciones (día, noche, tormenta, aviso de cada nivel, dato viejo, sin datos, nombres y textos largos) y se lee bien en todas.
- Nada de lo que sale está de relleno: cada dato se queda porque sirve para decidir algo (¿paraguas?, ¿abrigo?, ¿me fío del dato?).
- El mismo dato se escribe igual en los tres tamaños y en la app.
- Si va a llover en las próximas horas, el widget lo dice.
- Hay una forma de ver los próximos días sin abrir la app.
- El widget nunca enseña un dato viejo sin avisarlo, tampoco con un aviso activo.

## Qué no entra
- Elegir el sitio del widget (026). No se añade pantalla de configuración ni se refrescan sitios guardados en segundo plano.
- Datos nuevos guardados o enviados: lluvia y días salen de `snapshot.json`, que ya los trae. `PRIVACY.md` no cambia. Si algo de lo que se quiere hacer lo cambiaría, no se hace y va a la lista de propuestas.
- Que el widget descargue, botón de refrescar con descarga propia, o cambios en la cadencia del refresco.
- Dependencias nuevas.
- La pantalla principal, Ajustes y la ventana del día, salvo lo imprescindible para que widget y app digan lo mismo.
- Publicar la estable. `versionName` se queda en 1.1.0 (aún sin estable).

## Cómo se hace

### Cómo está hoy
Todo en `app/src/main/java/com/trastealabs/tiempo/widget/`:
- `WeatherWidget.kt`: un solo `GlanceAppWidget` con `SizeMode.Exact`, para los dos receptores (`WeatherWidgetReceiver` 4×1 y `WeatherWidgetLargeReceiver` 4×2, en `res/xml/weather_widget_info.xml` y `weather_widget_large_info.xml`).
- El widget no son textos de Glance: `WidgetLayouts.kt` pone **una imagen** que pinta `WidgetPainter.kt` en un Canvas, con el velo medido de `WidgetVeil.kt`. Por eso el texto no sigue el tamaño de letra del sistema y TalkBack lee una sola descripción (`widgetDescription` en `WidgetFrame.kt`).
- `WidgetModel.kt`: `widgetLayout()` elige SMALL (ancho < 250 dp), MEDIUM (alto < 130 dp) o LARGE; `widgetBadge()` decide la píldora; `dataTime()` la hora del dato; `WIDGET_STALE_S` = 90 min.
- Contenido: LARGE = sitio, temperatura, cielo o frase de IA, «Máx 26° · Mín 13°», «Ahora» + 5 horas, píldora (aviso, nube tachada u hora del dato). MEDIUM = sitio, temperatura, cielo, «26° / 13°», 3 horas. SMALL = icono, temperatura, «Córdoba · 26°/13°».
- Solo enseña «donde estoy». Tocar abre `MainActivity`. Sin ajustes propios.
- Repintan: fin de cada refresco, parte de IA guardado, alarma de respaldo (30 min), alarma de medianoche. Nada más.
- Tests en `app/src/test/java/com/trastealabs/tiempo/widget/` (6 ficheros, unos 113 tests): composición, marco, modelo, pintor (contraste ≥ 4,5 en las 14 fotos, memoria), velo y `WidgetMatchesAppTest`.
- Demo: `DemoReceiver` (`app/src/debug/.../demo/`), extras `scene`, `badge`, `level`, `long`, `phrase`, `age`, `moon`, `bare`.

### Hallazgos de partida (leídos en el código, sin ejecutar)
La revisión los confirma, los arregla y busca más del mismo tipo.

Funcionamiento:
1. **Un aviso tapa el dato viejo.** `widgetBadge` devuelve el aviso antes de mirar si el dato tiene más de 90 min o falló el último intento: con aviso activo, ningún tamaño ni TalkBack dicen que la previsión es de hace horas. Decidido: se ven las dos cosas.
2. **Cambio de zona horaria no repinta** (`RefreshAlarmReceiver`, solo reprograma la mañana): tras un viaje, «hoy» y las horas pueden estar mal hasta la siguiente alarma.
3. **El toque no lleva `EXTRA_OPEN_HERE`** aunque los comentarios de `MainActivity.kt` dicen que sí. Comprobar en el emulador qué pasa con la app abierta en un sitio guardado: tocar el widget (que enseña «donde estoy») tiene que llevar a «donde estoy». Test que lo fije.
4. La edad del dato solo se recalcula al repintar. Comprobar que con el móvil sin red la nube tachada llega (lo arregló el 024 con la alarma de respaldo) y que no hay otro hueco.

Coherencia y lectura:
5. Máx/mín de tres formas: «Máx 26° · Mín 13°», «26° / 13°», «26°/13°». Una sola regla, la de la app.
6. Fechas: el widget dice «28 oct» y la app tiene una regla única («8/6», `domain/Format.kt`). «sept» de cuatro letras.
7. Sin conexión solo sale un icono y una hora; las palabras solo en TalkBack. Dato reciente: la hora solo en LARGE.
8. El aviso se llama distinto según tamaño (fenómeno entero, primera palabra, «Aviso»). «Temperaturas» a secas no dice nada: ¿máximas o mínimas?
9. TalkBack: en SMALL lee «Aviso amarillo: Aviso»; no lee las horas; el estado vacío de SMALL lee el texto largo.
10. La vista previa del selector (`res/layout/widget_preview.xml`, un degradado azul con «Abre la app para empezar») no se parece al widget real, y es la misma para los dos.
11. La documentación habla de dos tamaños; el código tiene tres. Anchos de 3 celdas sin medir: pueden caer en SMALL.

Valor:
12. Ningún tamaño habla de lluvia, que es la pregunta más frecuente a un widget del tiempo.
13. En LARGE, «Ahora» repite la temperatura grande. La palabra del cielo repite el icono.
14. El texto ignora el tamaño de letra del sistema (anotado en `DESIGN.md`). Valorar si puede seguirlo hasta un tope sin romper la composición; si no sale limpio, a la lista de propuestas.

### Enfoque
**Primero ver, luego tocar.** El primer bloque da la herramienta para mirar: una hoja de contactos que pinta con `paintWidget` todos los tamaños × todas las situaciones a PNG (los tests del pintor ya lo ejecutan en JVM), más lo que falte en `DemoReceiver` para lo nuevo. Con la hoja se revisa en minutos lo que en el emulador costaría horas, y sirve de antes y después. El emulador queda para lo que la hoja no ve: el widget puesto de verdad, redimensionar, el toque, el selector, TalkBack y el repintado.

**Revisión con criterio escrito.** Cada tamaño se juzga con estas preguntas y la respuesta queda en la entrega:
- ¿Qué decide el usuario con cada dato? Lo que no ayude a decidir, fuera.
- ¿Se lee a un brazo de distancia, sobre la foto más difícil, de día y de noche?
- ¿Dice lo mismo que la app, con las mismas palabras y redondeos?
- ¿Qué pasa en los bordes: −12°, 41°, «Sanlúcar de Barrameda», aviso largo, frase de IA de 55 caracteres, 0 y 100 % de lluvia, dato de ayer, sin datos?
- ¿Se nota la jerarquía (lo primero que se ve es lo más importante)?

**Rediseño.** Libre dentro de `DESIGN.md` (Cristal aplicado a esta app) y de lo que ya protege los tests: foto del cielo, velo medido, contraste ≥ 4,5, presupuesto de memoria. La composición de cada tamaño sale de la revisión, no de aquí; lo que sí va decidido:
- Un aviso y un dato viejo se ven a la vez.
- Una sola forma de escribir máx/mín, horas, fechas y edad del dato, compartida con la app (funciones de `domain/`, no cadenas sueltas en el pintor).
- Sin conexión se dice con palabras donde quepa.
- La jerarquía es: temperatura de ahora → lo que viene (lluvia, cambio) → sitio y edad del dato.

**Lluvia.** Con `HourPoint.precipProbability` y `precipMm`, y `DayPoint.precipProbabilityMax`:
- En las horas, la probabilidad cuando sea relevante (umbral a decidir mirando la hoja; que no salga un «5 %» en cada celda).
- Una línea que diga lo que viene cuando viene algo: «Lluvia a las 17:00», «Lluvia hasta las 19:00». Si la app ya tiene esa frase en las reglas (`Summary.kt`), se reutiliza; no nace una segunda redacción.
- La frase de la IA del 4×2 y la línea de lluvia no pueden contradecirse ni pisarse: decidir quién manda y fijarlo con test.
- A la IA no se le envía nada nuevo.

**Próximos días.** Con `snapshot.daily`: día de la semana, icono, máx y mín, y lluvia si la hay. Recomendado: un tamaño alto (4×3 = el 4×2 más una fila de días), que sale al estirar y se ofrece también en el selector. Si en la hoja un 4×2 «de días» (días en lugar de horas) se lee mejor, vale; lo que no vale es perder la temperatura de ahora. El umbral de alto se mide: en el OPPO 4×1 ≈ 82 dp y 4×2 ≈ 146 dp, el 4×3 está sin medir.

**2×1.** Se decide con la hoja y el emulador: si a ese tamaño se leen temperatura, cielo y lo que viene, se ofrece en el selector con su vista previa; si no, se sube el mínimo de redimensionado y se borra el código. Sin término medio.

**Propuestas.** Lo que se le ocurra a la revisión y no entre aquí va en la entrega como lista corta con recomendación (qué, para qué, cuánto cuesta). «Elegir el sitio» ya está decidido y va al 026: no se propone, se deja preparado lo que salga gratis (por ejemplo, que el pintor reciba el estado del sitio en vez de leer «donde estoy» por dentro).

## Bloques
Construcción: Opus, esfuerzo alto (toca el widget y arregla código existente). Una sesión.

1. **Hoja de contactos y demo** · normal · un test o tarea que deja en `app/build/` los PNG de todos los tamaños × situaciones, y los extras de `DemoReceiver` que falten (lluvia, días). Se guarda el «antes».
2. **Recorrido** · normal · revisar con la hoja y en el emulador (widget puesto, redimensionar, toque, selector, TalkBack, sin red, medianoche, cambio de zona). Sale la lista de hallazgos definitiva y la composición de cada tamaño, y la decisión del 2×1.
3. **Funcionamiento y coherencia** · normal · hallazgos 1–11 y los nuevos: aviso + dato viejo, repintado, toque, una sola regla de formatos, TalkBack. Cada uno con su test.
4. **Rediseño y lluvia** · normal · la composición nueva de cada tamaño con la lluvia dentro.
5. **Próximos días** · normal · el tamaño con días, su receptor y su entrada en el selector.
6. **Selector y papeles** · rutinario · vistas previas que se parezcan a cada widget, etiquetas y descripciones, `DESIGN.md`, `CLAUDE.md` (tamaños y umbrales medidos) y `ESTADO.md`.

## Cómo se comprueba
- `check` en verde.
- Tests nuevos: aviso con dato viejo (los tres tamaños y TalkBack); reglas de la lluvia en los límites (nada, toda la tarde, empieza ahora, acaba ahora, sin probabilidad, 0 y 100 %); frase de IA frente a línea de lluvia; fila de días (cambio de mes, día sin datos, menos días de los esperados); formatos iguales a los de la app (ampliar `WidgetMatchesAppTest`); contraste ≥ 4,5 y memoria también en el tamaño nuevo; toque que abre «donde estoy»; repintado al cambiar la zona.
- Hoja de contactos antes y después, mirada entera.
- En el emulador (`PersonalOS`, «Tiempo dev», datos de la demo): poner cada widget desde el selector, redimensionar por todos los tamaños, recorrer las situaciones con `DemoReceiver`, tocar con la app en un sitio guardado, TalkBack en cada tamaño, modo avión hasta ver la nube tachada.
- Capturas para la entrega: solo de la demo, a unos 450 px, antes y después de cada tamaño.
- La entrega dice qué quedó «solo en tests» y qué queda para el OPPO.

## Ayudas externas
Las skills `android-skills:glance-appwidget-updates-and-memory` y `android-skills:glance-canonical-layouts` como referencia (tamaños, vistas previas, memoria de los bitmaps). Impeccable `critique` sobre la hoja de contactos en el bloque 2, obedeciendo a `DESIGN.md`. Ninguna más.

## Trampas
- Los tamaños del emulador no son los del OPPO (3 px/dp, 4×1 ≈ 313×82 dp, 4×2 ≈ 328×146 dp). La hoja de contactos se pinta con las medidas del OPPO además de las del emulador, y los umbrales nuevos se dejan con margen.
- El bitmap del 4×3 es más grande: vigilar el presupuesto de memoria del pintor y el tope de `MAX_WIDGET_SCALE`.
- `force-stop` en el emulador borra alarmas y trabajos: no usarlo al probar el repintado.
- `DemoReceiver` escribe en el `snapshot.json` de la versión dev; el siguiente refresco real lo pisa. Para capturas, sin red o justo después del broadcast.
- Nunca `connectedAndroidTest`. Un solo `gradlew` a la vez.
- Lo que no se mueve no lleva cristal (`D24GuardTest`); el widget no lleva desenfoque en vivo.
- Cambiar el contenido cambia `WidgetMatchesAppTest` y los tests de `widgetDescription`: se actualizan con criterio, no se borran.
- Un receptor nuevo no aparece en los widgets ya puestos: quien tenga el 4×2 no ve los días hasta estirarlo o poner el nuevo. Decirlo en la entrega.

## Del usuario
- Antes: nada.
- Después de la entrega, una pasada en el OPPO con la beta que publique GitHub: poner y estirar cada widget en la cuarta página, ver que el tamaño con días salta donde debe con ColorOS y que todo se lee al sol.
