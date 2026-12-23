# 030 · La pantalla principal, con mejor gusto

Aprobado: 2026-12-23 · Uso semanal al empezar: 56 % (límite de 5 h al 48 %)

Segundo de tres encargos seguidos (029, 030, 031). Empieza cuando el 029 está en `main`.

## Qué se quiere y por qué
Álvaro quiere que la app gane en gusto visual. La auditoría dice que la escena y la cifra ya emocionan, y que lo que la deja en correcta es lo que se le ha ido pegando encima, casi todo en el mismo blanco. La idea del encargo es **quitar más que poner, y que la pantalla conteste antes de enseñar la tabla**. La maqueta que ha visto y aprobado Álvaro es `propuesta.webp`, en esta carpeta. Es la dirección, no una plantilla al píxel.

Al terminar:
- Las tarjetas de día son azul pizarra (ciruela con calor fuerte) y no marrón sucio, y hay un segundo tono de texto, así que se ve qué manda.
- Nada se corta en seco arriba ni abajo. El contenido pasa por detrás de las barras.
- Al bajar se queda arriba una barra con el sitio, la temperatura y Ajustes.
- La primera frase habla de hoy («Sin lluvia hasta el viernes. Hoy, hasta 26° hacia las 16:00»).
- La lista de días dice el número del día, sin anillos ni rayas repetidas.
- La ventana de un día cuenta cada cosa una vez.

El detalle, con fichero y línea, está en `hallazgos.md`. La línea «Dirección de arte» manda sobre la propuesta.

## Qué no entra
- La escena, sus fotos, la cifra de 112, la barra de temperaturas, la línea ámbar, el arco del sol, las tarjetas de noche y tormenta. Son lo bueno, no se tocan. De noche y tormenta son la referencia de cómo deben verse las de día.
- Dos columnas en tablet. Cuando la del móvil esté cerrada.
- Widget, icono, Sitios, Ajustes por dentro y hojas de viento, humedad, aire y polen. Son el 031.
- Publicar la estable.

## Cómo se hace
**Color (`ui/glass/Glass.kt:87`, `GlassTone.forPhoto`).** Tres tintas. Pizarra azul `rgb(10,28,88)` del 64 al 72 % para todo lo de día, añil `rgb(26,22,72)` del 60 al 68 % para las dos doradas y ciruela `rgb(52,18,64)` del 60 al 68 % solo para el calor fuerte. La misma tinta va al velo de la cabecera (`VeilInk` en `ui/Header.kt`) y al fondo de Ajustes y Sitios (FON-01, saturación de 1,3 a 1,4). Todo se mide en una sola pasada con `tools/medir_niveles.py` y `tools/build_looks.py`, con 4,5:1 en el punto más claro de cada foto. Con el velo nuevo:
- Dentro de las tarjetas hay un secundario al 80 %, solo para horas, mínimas, mm, % y detalles de fichas. Las frases, siempre al 100 %. La cabecera, sin tarjeta, sigue al 100 %.
- La sombra del texto (`glassTextShadow`) se queda solo en la cabecera.

**Barras.** Una receta para toda la app (main-01, SIT-01, PLAT-11). Fuera `safeDrawingPadding` del contenedor, los márgenes van dentro del desplazamiento. Velo de tinta arriba, del 55 al 0 %, solo desde que hay desplazamiento. Abajo, nada. El cristal de las barras nace en y=0, con borde solo por abajo. Se conserva el hueco del teclado en el buscador de Sitios.

**Cabecera (`ui/Header.kt`).** Se dibuja de una vez, porque cuatro cambios tocan los mismos 120 dp. «Donde estoy» encima del nombre, fecha, la cifra con −0,03 em y el «°» colgado fuera del centrado, «Despejado» en 22, «Máx · Mín» en 16 (con «Sensación» solo si difiere 2° o más) y «2° menos que ayer» en 14 con su flecha. Sin píldoras. La fiabilidad sale en ese último renglón solo si es media o baja. La luna baja al hueco entre el nombre y el grado, y las estrellas no caen en su disco ni en el texto. Fuera los reflejos de lente del sol. Los rayos se quedan. Casos que mandan: «Sanlúcar de Barrameda» de noche, −12° con luna, «Sin conexión» y un móvil de 360 dp.

**Ajustes arriba y barra plegada (main-02).** Decidido por Álvaro el 23-12-2026, y cambia lo que valía desde el 024. Engranaje de 24 dp sin círculo, a 16 dp del canto y a la altura de «Donde estoy», con zona táctil de 48. Con versión nueva, un punto blanco de 8 dp en él, y desaparece la línea del pie. Al salir la cifra por arriba entra la barra de cristal con tres cosas, que son el sitio con su flecha (abre Sitios), el icono con «24°» (vuelve arriba) y el engranaje. Con ahorro de batería, opaca. En los mensajes sin datos, Ajustes se queda donde está. Los créditos del pie, sin cápsula ni subrayado y con la misma zona táctil.

**Resumen (`domain/Summary.kt:49`).** Primera línea en 16 SemiBold, segunda en 14. Primero hoy. Con lluvia hoy manda la lluvia, como ahora. Con 35° o más manda el calor. Sin repetir el % ni los mm que ya da la lista. El rótulo «Resumen» queda para TalkBack. Con avisos, la franja del aviso hace de titular. Con la frase de la IA, su texto en 16 y «IA · 13:20» debajo. La regla nueva se escribe en `DESIGN.md`: **la frase da la conclusión, la gráfica o la fila da la cifra, y ninguna repite a la otra en la misma pantalla**.

**Horas y días.** Tres alturas de gráfica (194 con barras, 152 solo con %, unos 136 en seco). «sin lluvia» o «lluvia en mm» en la fila del título, y solo la cifra en cada celda. Columnas de un ancho que deje asomar media. Días con número («Jue 24»), filas de 48 dp, sin anillo ni rayas, y una sola marca «Desde el lunes, menos seguro» donde baja la confianza. TalkBack sigue leyendo la frase entera de cada fila.

**Ventana del día.** La franja de la foto lleva la frase del día y desaparece la tarjeta «Resumen del día». El alto sale del contenido, con 196 dp como mínimo. Un día que no es hoy se abre en las 08 o en la hora antes de llover. «Modelos» pasa a frase más gráfica de puntos.

`DESIGN.md` cambia en el mismo commit que cada decisión que rompe (niveles de texto del 019, sitio del cristal, píldora de fiabilidad del 024, anillo por fila del 003).

## Bloques
Construcción: Opus, esfuerzo **alto**. Una sesión, en la carpeta principal.

1. **Color y barras** · normal · main-06, FON-01, main-01, SIT-01, PLAT-11, PLAT-13, main-08. Va primero porque todo lo demás se mira encima.
2. **Cabecera y barra plegada** · normal · main-02, main-09, main-10, PLAT-03, luna, estrellas y reflejos. Y que tocar el widget deje la principal arriba del todo, pendiente del 029.
3. **Resumen y avisos** · normal · main-05 y lo barato de AVI-01 (la zona una sola vez, el título a 16 sp y del segundo aviso en adelante en filas de 48 dp).
4. **Horas y días** · normal · main-03, main-04, main-07, main-14, PLAT-01, PLAT-05.
5. **Ventana del día** · normal · main-11, main-12, main-13, la parte del día de LET-01 y PLAT-02.
6. **Papeles** · rutinario · `DESIGN.md`, `ESTADO.md` y la demo de noche con amanecer y anochecer del mismo día, para que salga la ficha de la luna.

## Cómo se comprueba
- `check` en verde. `TextLevelsTest` y `D24GuardTest` ampliados a lo nuevo, no relajados.
- Tests nuevos: las frases del resumen en sus límites (seco, lluvia hoy, lluvia otro día, 35°, pasadas las 20:00, sin datos de mañana), la marca de «menos seguro» (nunca, desde hoy, solo el último día, sube y baja), alturas de la gráfica, contraste de las tres tintas en las 14 fotos.
- Recorrido en el emulador con todas las escenas de la demo, a 360 y a 448 dp, con letra al 100, 130 y 200 %. Antes y después de cada una, miradas una a una contra `propuesta.webp`.
- Desplazamiento medido con `tools/medir.sh desplazar` antes y después de la barra plegada. Si empeora, la barra va opaca.
- Una pasada de Impeccable `critique` sobre las capturas, obedeciendo a `DESIGN.md`.

## Ayudas externas
Impeccable (`critique`), una vez, con los bloques 1 a 5 hechos.

## Trampas
- Las mismas del 029 sobre memoria del PC, `adb -s` y un solo `gradlew`.
- `PhotoLooks.kt`, `ScreenLooks.kt` y `TextBackdrops.kt` los generan los scripts de `tools/`. No se editan a mano.
- La barra plegada sale de `glass/GlassTopBar.kt`, para que `D24GuardTest` no se abra a más ficheros. No se compone con el desplazamiento, se lee al dibujar.
- La cifra que viaja (`TravelingNumber.kt`) usa cifras de ancho fijo mientras cuenta. El último paso entra ya en proporcional, sin salto.
- `ModalBottomSheet` vive en otra ventana. `localPositionOf` respecto a la principal revienta la app.

## Del usuario
- Antes, nada.
- Después, mirar la beta en su móvil un par de días, de día y de noche.
