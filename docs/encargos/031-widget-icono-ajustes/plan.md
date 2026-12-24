# 031 · Widget, icono, Sitios y Ajustes

Aprobado: 2026-12-23 · Uso semanal al empezar: 6 % (límite de 5 h al 46 %)

Tercero de tres encargos seguidos (029, 030, 031). Empieza cuando el 030 está en `main`, porque usa sus tintas, sus márgenes y su barra.

## Qué se quiere y por qué
El widget es lo que más se mira y el icono es la cara de la app. Al terminar:
- El widget se entiende sin leer. Cifra, icono grande del cielo y frase, seguidos y juntos.
- De noche nunca hay una placa clara en el escritorio.
- Si dice «Lluvia a las 16:00», la fila de horas llega a las 16:00. Un aviso nunca sale cortado en «Tempe…».
- El icono enseña el sol, que hoy está dibujado y tapado entero por la nube.
- En Sitios se distingue el tiempo de cada uno sin leer. Ajustes cabe en una pantalla y habla de decisiones.
- Las hojas de viento, humedad, aire y polen contestan con una frase antes de enseñar la tabla.
- En la tablet nada se estira de lado a lado.

La maqueta que ha visto Álvaro es `propuesta.webp`, en esta carpeta. El detalle está en `hallazgos.md`, y la línea «Dirección de arte» manda.

## Qué no entra
- Elegir el sitio de cada widget (027), Play Store (028).
- El 2×2 y el 4×4 con diseño propio (W12), la tira de 24 horas de Datos técnicos (AJU-02 completo) y la principal en dos columnas para tablet. Quedan apuntados.
- Letra grande del sistema en el widget.
- Tema claro en Sitios. Las postales llevan siempre letra blanca.
- Publicar la estable.

## Cómo se hace
**Widget (`widget/WidgetPainter.kt`, `WidgetFrame.kt`, `WidgetBackdrop.kt`).** Se monta de una vez, porque los cambios se reparten el mismo alto.
- Cifras proporcionales, −0,02 em desde 36 sp y signo menos de verdad (U+2212), también en la app. Temperatura a 45 sp en 4×1, 3×1 y 2×1.
- El hueco junto a la cifra (38 dp en 4×2 y 4×3, 28 en 3×2) es siempre del cielo de ahora. En noche despejada lo ocupa la luna real. En el 4×1, el creciente de siempre si la luna no queda bien a tamaño real. Nunca dos lunas.
- A la derecha, dos líneas alineadas a la izquierda. Primero la lluvia, la frase o el cielo, y debajo el máx · mín, que nunca va más grande que lo de encima.
- «Madrid · 10:20» junto al nombre. La esquina queda para aviso o «Sin conexión». Si no cabe, se acorta el nombre, nunca la hora.
- Seis columnas de horas, «11 h», con el % en su propia línea bajo la temperatura solo si hace falta.
- Tres fondos de noche nuevos (nublado `#2F3B55`→`#141B2E`, niebla `#36405A`→`#1A2033`, nieve `#3B4F70`→`#1A2740`). El de 30 a 37° pasa por malva (`#2360A6`→`#4A4474`, brillo `#D9702E` al 75 %).
- «Calor» y «Frío» cuando el nombre oficial no quepa. Píldora crema con letra roja solo sobre el fondo de 38° o más. TalkBack dice siempre el nombre oficial.
- La lluvia deja de decidirse leyendo el texto en español (C11). Tope de píxeles y `onCompositionError` (PLAT-16).

**Icono.** Decidido por Álvaro el 23-12-2026, el A de la maqueta, con fondo azul `#3A76B4`→`#17406F`. Sol de radio 14 en (47,47) detrás de la nube crema, según W01. Capa monocroma, el mismo glifo en `ic_notification.xml` y el fondo de arranque en el mismo tono. Hay que cambiar la fila de El Tiempo en el `iconos.md` del manual de la casa, y eso lo hace la sesión principal al cierre.

**Sitios.** Un color por tipo de tiempo de día (los del widget para despejado, lluvia, tormenta y calor, nublado `#5A6880`→`#3C485E`, niebla `#6A6864`→`#484745`, nieve `#467488`→`#2D5268`), y de noche y al atardecer la foto de hoy. Icono del cielo junto a la palabra. «Borrar» baja a la línea de «Guardados». «Donde estoy» sin permiso lleva su píldora «Dar permiso». La mínima nunca por encima de la de ahora (SIT-03). Botones de la casa sin doble borde, a 48 dp (SIT-05).

**Ajustes.** Una tarjeta de cinco filas de 72 dp, que son Parte de la mañana, Inteligencia artificial, Refrescos del widget, Versión y Acerca de. La inteligencia artificial pasa a su propia página, con proveedor, clave, privacidad y gasto. La tarjeta de versión nueva sale arriba solo cuando la hay, con un botón. Datos técnicos, en la versión barata de AJU-02. El consejo de batería deja de hablar de ColorOS en móviles que no lo son (PLAT-17).

**Hojas y pregunta.** Mismo esqueleto en las cuatro, icono y nombre, respuesta a 24/32 hecha con reglas fijas, tabla debajo y escala al pie. En la pregunta, la respuesta a 22/30, tres ejemplos que rellenan el campo y el fallo diciendo qué probar. TalkBack anuncia la respuesta.

**Tablet.** Ancho máximo de 640 dp centrado en todas las pantallas y hojas, también mensajes, esqueleto y buscador. Sitios, en rejilla de columnas de 320 dp como mínimo. El tope va en la columna de dentro, para poder desplazar desde los lados.

## Bloques
Construcción: Opus, esfuerzo **alto**. Una sesión, en la carpeta principal.

1. **Widget, composición** · normal · W03, W04, W05, W08, W09, W10, W11, C11. Con la hoja de contactos delante, antes y después.
2. **Widget, fondos y avisos** · normal · W06, W07, W13, lo barato de W14, PLAT-16. Vistas previas del selector regeneradas a densidad 3.
3. **Icono** · normal, corto · W01, PLAT-14.
4. **Sitios** · normal · SIT-02, SIT-03, SIT-04, SIT-05 y las postales de LET-01.
5. **Ajustes** · normal · AJU-01, AJU-02 barato, AJU-03, PLAT-17.
6. **Hojas y pregunta** · normal · HOJ-01, PRE-01, PLAT-02, PLAT-06, PLAT-18.
7. **Tablet** · rutinario · TAB-01 (primera parte) y PLAT-04. El patrón se hace en Ajustes y se repite.
8. **Remates** · rutinario · capturas del README (W02), `DESIGN.md`, y el perfil de arranque regenerado con dos recorridos (REN-01), arreglando antes `tools/bench.sh:83`, que hoy coge solo el primer fichero. REN-09.

## Cómo se comprueba
- `check` en verde. `WidgetBackdropTest`, `WidgetPainterTest` y `WidgetMatchesAppTest` ampliados, no relajados.
- Hoja de contactos de todos los tamaños × situaciones, mirada entera, con «Sanlúcar de Barrameda», −12°, 41°, aviso rojo, lluvia todo el día, dato de ayer y las lunas.
- En el emulador: widget puesto en cada tamaño, de día y de noche, icono en el lanzador con y sin iconos temáticos, Sitios con diez guardados, Ajustes con clave inventada y sin ella, versión nueva (`--es update`), las cuatro hojas, letra al 200 %, y todo otra vez con tamaño de tablet.
- Claude no abre la sección de inteligencia artificial de una app con datos reales. Solo la demo o la dev con una clave inventada.

## Ayudas externas
Impeccable (`critique`), una vez, sobre la hoja de contactos del widget y las capturas de Ajustes y Sitios.

## Trampas
- Las mismas del 029 sobre memoria del PC, `adb -s` y un solo `gradlew`.
- Medidas reales en el OPPO: 4×1 ≈ 313×82 dp y 4×2 ≈ 328×146 dp. Lo que cabe en el emulador puede no caber allí.
- Hay widgets puestos. Un cambio de composición se ve en el siguiente refresco, sin tener que volver a ponerlos.
- El icono cambia al actualizar y algunos lanzadores guardan el viejo un rato.
- El perfil de arranque se genera **solo en un emulador**, al final del todo.

## Del usuario
- Antes, nada.
- Después, mirar en su móvil el widget al sol y de noche, y el icono en el escritorio.
