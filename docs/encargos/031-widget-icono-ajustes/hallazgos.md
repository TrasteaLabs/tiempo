# 031 · Hallazgos

Detalle de la auditoría del 23-12-2026 sobre la 1.1.0. Las rutas sin prefijo cuelgan de `app/src/main/java/com/trastealabs/tiempo/`. El `plan.md` dice qué se hace y qué no. Si algo de aquí no coincide con el plan, manda el plan. Las líneas son las del commit `81bd7d3`.

## Bloques 1 y 2 · Widget

### W03 · El widget dice «Lluvia a las 16:00» y la fila de horas se acaba a las 15:00
`widget/WidgetPainter.kt:611` · gravedad alta · esfuerzo medio

- Propuesta: Seis columnas siempre desde 300 dp de ancho (cuatro en 3×2), las mismas para horas y días. El % deja de ir al lado del icono y baja a su propia línea bajo la temperatura, como en la gráfica de la app, a 11 sp y con el alfa secundario. Cada columna queda así: etiqueta 14, icono 20, temperatura 14 y % 12, en total 60 dp. Si ninguna hora visible lleva %, esa línea no se reserva. Lo he probado en maqueta a 328×146 y la cifra de 57 sigue cabiendo, con unos 5 dp libres por arriba y por abajo. Las columnas se justifican a los márgenes, con los centros repartidos entre 14+15 y ancho−14−15. Hoy la primera hora empieza a 22 o 26 dp mientras el alfiler lo hace a 16, y la última acaba 8-13 dp antes que «Despejado». Después, regenerar las vistas previas a densidad 3, porque salen a 2 y se ven blandas.
- Decisión que cambia: DESIGN.md, Widget: «el % junto al icono desde 20 %». Pasa a ir debajo de la temperatura. La regla del 20 % se queda.
- **Dirección de arte (manda):** Decir «Lluvia a las 16:00» y acabar la fila a las 15:00 es quitar justo la hora que importa. El % al lado del icono además lo saca de su eje. Seis columnas fijas y el % en su línea, bajo la temperatura, solo si hace falta. En los días del 4×3, seis columnas también, pero bajando a cinco si alguna pareja no cabe entera («−12° −15°»). Se monta con W04, W05 y W09 de una vez, porque se reparten el mismo alto.

### W04 · Las cifras van separadas («2 4 °», «1 1 °») y eso le quita tamaño a la temperatura del 4×1 y del 2×1
`widget/WidgetPainter.kt:228` · gravedad alta · esfuerzo pequeño

- Propuesta: Quitar tnum de todo el widget y poner −0,02 em en las cifras de 36 o más. Con lo que se ahorra, la temperatura del 4×1 y del 2×1 sube de 36 a 45 sp (displayMedium). «24°» a 45 sin tnum mide 64 dp, solo 6 más que ahora a 36. El sitio baja de 16/600 a 14/500, porque es el dato que menos cambia. Probado en maqueta a 313×82, caben cifra, «Despejado», «Máx 26° · Mín 12°» a 12 y tres horas, y la píldora «Tormentas» entra entera donde hoy sale «Tormen…». De paso, usar el signo menos de verdad (U+2212, la fuente lo trae) en `deg()` de WidgetFrame.kt:89, porque el guion de «-12°» se ve corto y pegado al 1. En la cabecera de la app (Header.kt:197) pasa lo mismo, y tnum podría quedarse solo mientras la cifra viaja.
- **Dirección de arte (manda):** Se ve en todas las hojas, «2 4°», «1 1°». Quitar las cifras de ancho fijo junta el número y deja crecer la temperatura en los tamaños pequeños, que son los que se miran de lejos. Con main-10, misma regla. Temperatura a 45 en 4×1, 3×1 y 2×1, y el sitio a 14/500. En el 2×1 son 82 dp de alto con una píldora debajo, así que la caja de la cifra va con su alto real y no con los 52 de línea.

### W05 · El icono del tiempo de ahora mide lo mismo que los de las horas, y en el 4×1 menos
`widget/WidgetPainter.kt:582` · gravedad alta · esfuerzo medio

- Propuesta: Leer de izquierda a derecha cifra, icono y texto, todo junto. En 4×2 y 4×3 (328 dp) la cifra de 57 empieza en 14, el icono de ahora va a 38 dp y 8 dp después de la cifra, centrado con ella, y 10 dp más allá una columna alineada a la izquierda. Arriba, la lluvia, la frase o la palabra del cielo en 14/500, sin icono propio. Debajo, «Máx 26° · Mín 12°» en 14/400. Con lluvia prevista se ve un sol grande y al lado «Lluvia a las 16:00», que es lo que pasa de verdad. En 3×2 el icono baja a 28 y, si no cabe, se queda como hoy. En el 4×1 el icono de la línea sube de 15 a 18 y en el 2×1 de 24 a 32, quitando la nube pequeña repetida delante de «Lluvia todo el día». Lo he pintado a escala real y cabe en los tres tamaños.
- Decisión que cambia: No contradice ninguna escrita. Hay que añadir en DESIGN.md, Widget, que el icono de ahora es el del cielo y no el de la lluvia que viene.
- **Dirección de arte (manda):** Hoy hay que leer una palabra pequeña en la otra punta para saber qué tiempo hace. Cifra, icono grande y texto seguidos se entienden sin leer, y «Lluvia a las 16:00» deja de ir con una nube a pleno sol. Unir con W08 y W11. El hueco de 38 dp junto a la cifra es del cielo de ahora, y en noche despejada lo ocupa la luna real. A la derecha, dos líneas alineadas a la izquierda. La primera es la lluvia, la frase o el cielo, y la segunda, el máx · mín. Con «−12°» o en 3×2, el icono baja a 28 antes que partir el texto.

### W08 · Lo importante sale más pequeño que lo secundario, y la lluvia se parte dejando una palabra suelta
`widget/WidgetPainter.kt:480` · gravedad media · esfuerzo pequeño

- Propuesta: Dar a la lluvia estrecha la misma forma que tiene «Despejado / Máx · Mín», con dos líneas hechas a propósito. Arriba «Lluvia» o «Nieve» en 14/500 con su icono, y debajo «a las 16:00», «hasta las 13:00» o «todo el día» en 12/400. Se corta siempre detrás de la primera palabra y nunca antes de la hora. En maqueta a 313×82 queda limpio y con aire. Para la frase de la IA, probar primero 14/400 en dos líneas y bajar a 12 solo si no cabe. Y una regla general, que el máx · mín nunca vaya más grande que lo que tiene encima, así que si arriba hay 12, abajo también 12.
- **Dirección de arte (manda):** «Lluvia todo el / día» y una noticia más pequeña que la referencia se ven en media hoja del 4×1. Va dentro de W05. «Lluvia» arriba en 14/500 y «a las 16:00» debajo en 12, cortando siempre ahí. Y la regla de que el máx · mín nunca vaya más grande que lo que tiene encima.

### W09 · «11:00 12:00 13:00» se lee como una sola tira de ceros, y en el 4×1 las horas no casan con la izquierda
`widget/WidgetFrame.kt:122` · gravedad media · esfuerzo pequeño

- Propuesta: Etiqueta «11 h», que son unos 19-24 dp sin tnum. Entre horas quedan 16 dp o más y se entiende sin título. Si la zona horaria cae en media hora se escribe «11:30» entero, y TalkBack sigue leyendo «11:00». En el 4×1, colgar las tres filas de la rejilla de la izquierda, con la etiqueta en la misma línea base que el sitio, la temperatura en la misma que la cifra grande y el icono, a 20 dp, a mitad de camino. La última columna acaba a 12 dp del borde, igual que empieza el alfiler.
- Decisión que cambia: Ninguna escrita sobre lo que se ve. DESIGN.md solo fija «11:00» para lo que lee TalkBack, y eso se queda.
- **Dirección de arte (manda):** En el 4×1 «11:00 12:00 13:00» es una tira de ceros con 5 dp entre horas. Las líneas base desparejadas también se notan. «11 h» en todos los tamaños y las tres filas del 4×1 colgadas de la rejilla de la izquierda. Las frases siguen con la hora completa, «a las 16:00».

### W10 · El «10:20» suelto de la esquina parece un reloj parado
`widget/WidgetPainter.kt:380` · gravedad media · esfuerzo pequeño

- Propuesta: Escribir «a las 10:20» en 12/500 con el alfa secundario. Son 57 dp y cabe en 4×2, 4×3 y 3×2, también con la luna. Solo si el nombre del sitio lo necesita vuelve a «10:20». Así se lee «Madrid, a las 10:20, 24°», la misma voz que «Lluvia a las 16:00».
- Decisión que cambia: DESIGN.md, Widget: «hora del dato como «10:20»». Se le añade «a las» delante cuando es de hoy.
- **Dirección de arte (manda):** Una hora suelta en la esquina de un escritorio parece un reloj parado. La queja es buena, y «a las 10:20» solo en esa esquina seguiría suelto. Llevarla junto al nombre, «Madrid · 10:20», con la hora en 400 y el tono secundario. Es la forma que el widget ya usa cuando el dato es viejo con aviso, y la misma de la cabecera de la app. La esquina derecha queda libre y solo se ocupa cuando hay algo que decir, aviso o sin conexión. Si el nombre es largo, se acorta el nombre, nunca la hora.

### W11 · De noche salen dos lunas, el icono de media luna y la luna real, que puede tener otra fase
`widget/WidgetPainter.kt:524` · gravedad media · esfuerzo medio

- Propuesta: Cuando toca luna real, que ocupe el sitio del icono de ahora en vez de añadirse. En el 2×1, disco de 28-30 dp donde hoy va el creciente. En 4×2 y 4×3, disco de 36-38 dp al lado de la cifra, en el hueco del icono grande (ver W05). En el 4×1, 18 dp en la línea de «Despejado». El creciente queda solo para las celdas de hora y para cuando la luna no se ve. La fila de arriba se limpia y desaparece el cálculo que le guarda sitio. La luna de verdad en el escritorio sería el detalle que distingue este widget de los demás.
- Decisión que cambia: DESIGN.md, Widget: «La luna solo si caben antes el nombre, la hora del dato y el aviso». Deja de competir con ellos.
- **Dirección de arte (manda):** Dos lunas, y con fases distintas, es un despiste. Con la real al lado de la cifra el widget gana su detalle más bonito. Va con W05, ocupa el sitio del icono de ahora. En el 4×1, 18 dp son pocos para que se aprecie la fase, así que solo va ahí si queda bien a tamaño real. Si no, el creciente de siempre y ninguna luna arriba.

### W06 · De noche con nubes, niebla o nieve el widget es una placa clara que deslumbra y parece de día
`widget/WidgetBackdrop.kt:127` · gravedad alta · esfuerzo medio

- Propuesta: Añadir tres fondos nocturnos con tinta clara. Noche nublada, #2F3B55 → #141B2E con brillo #8294BC al 22 % arriba a la derecha. Niebla de noche, #3A4150 → #1C212C con brillo #9AA3B5 al 20 % en el centro. Nieve de noche, #3B4F70 → #1A2740 con brillo #B9CBE6 al 20 %. Contraste calculado en el peor punto con el texto secundario al 88 %, 8,0, 7,6 y 5,9 a 1. La noche nublada la he visto en maqueta y encaja con NIGHT_CLEAR sin confundirse, porque es más gris y no lleva luna. Lluvia y tormenta ya son oscuras y valen igual. `WidgetBackdropTest` los vigila solo con añadirlos.
- Decisión que cambia: DESIGN.md, Widget (026): «uno por tipo de tiempo e igual de día que de noche; solo el despejado de noche es distinto». Se gana al quitar el deslumbramiento nocturno y porque la app sí distingue la noche en todas sus fotos.
- **Dirección de arte (manda):** Una placa casi blanca a las 23:00 es lo más brillante del móvil, y al tocarla la app abre en azul marino. La decisión del 026 pensaba en el tipo de tiempo, no en la noche. Los tres fondos propuestos, que he pintado y funcionan. La niebla de noche, un punto más azul (#36405A a #1A2033), porque la gris queda sin vida al lado de las otras dos.

### W07 · El aviso rojo de calor es el que peor se ve, rojo sobre teja y cortado en «Tempe…»
`widget/WidgetBackdrop.kt:145` · gravedad alta · esfuerzo pequeño

- Propuesta: 1) Cuando el color del aviso no llegue a 3:1 con el fondo y la tinta sea clara, dar la vuelta a la píldora, con fondo crema #FFF4EE y texto y triángulo en rojo #B3261E. Da 6:1 el texto y 5,5:1 la píldora contra la teja, y salta a la vista. 2) Un nombre corto solo cuando el oficial no quepa entero, «Calor» para Temperaturas máximas, «Frío» para mínimas, y en general una palabra completa antes que un recorte. «Calor» mide 30 dp y deja sitio a «Calor · hasta las 21:00» en el 4×2. TalkBack y la app siguen diciendo el nombre oficial de AEMET.
- Decisión que cambia: DESIGN.md, Widget: «aviso con el fenómeno entero» y «las de aviso conservan su color con borde de 1 dp». El nombre entero se mantiene donde cabe. Hoy ya no se cumple, porque sale cortado.
- **Dirección de arte (manda):** «Tempe…» en el aviso más grave es un fallo de fondo. Y rojo sobre teja solo se salva por el filo. Lo primero, el nombre corto, «Calor» y «Frío» cuando el oficial no quepa. La píldora crema con letra roja, solo sobre el fondo de 38° o más, donde el rojo se pierde. En los azules, la lluvia y la noche el rojo destaca y debe seguir rojo, para que el color oficial no cambie según el día.

### W13 · El fondo de 30 a 37° pasa por gris y marrón, que es el color de verano menos apetecible
`widget/WidgetBackdrop.kt:46` · gravedad media · esfuerzo pequeño

- Propuesta: Hacer que el azul llegue al calor por el malva, con top #1F5A98, bottom #5A3A6E, brillo #D0561A al 85 %, centro en (0,95, 1,25) y radio 1,0. En maqueta se ve un atardecer limpio, azul arriba a la izquierda y brasa abajo a la derecha, sin gris en medio, y se distingue tanto del azul de 24° como del teja de 38°. El peor punto con el texto secundario da 4,67:1, dentro de la regla. Después habría que repasar que no se confunda con el violeta de tormenta. No debería, porque la brasa ocupa media tarjeta.
- **Dirección de arte (manda):** Pintados lado a lado, el de hoy pasa por ceniza y marrón, y con malva se ve calor. Es el fondo de medio verano y son cuatro números. Un punto menos de brasa que la propuesta, para que a mediodía no parezca un atardecer. Arriba #2360A6, abajo #4A4474, brillo #D9702E al 75 %, centro en (0,95, 1,3) y radio 0,95. En mi cálculo el blanco queda a 5,1 a 1, y falta medir el secundario.

### W14 · El widget recién puesto es gris sobre gris y parece desactivado, y en el 3×1 el botón casi toca los bordes
`widget/WidgetPainter.kt:290` · gravedad baja · esfuerzo pequeño

- Propuesta: Usar el azul de cielo (CLEAR_MILD) como fondo sin datos y como fondo previo, con la acción en píldora blanca y texto tinta #151C2B, que es la acción principal de Cristal sobre oscuro. Píldora de 40 dp de alto. Pasar a «Abre la app» siempre que la píldora larga no deje 16 dp libres a cada lado, y así el 3×1 y el 3×2 quedan centrados y con aire.
- Decisión que cambia: DESIGN.md, Widget: «Sin datos, el de nublado».
- **Dirección de arte (manda):** Solo lo ve quien pone el widget antes de abrir la app, una vez. Lo que sí molesta es el botón del 3×1, a 4 dp de los bordes. Hacer ya lo de «Abre la app» en corto cuando no queden 16 dp a cada lado. El fondo azul con píldora blanca, si se toca el pintor de todas formas.

### C11 · La lluvia del widget se decide leyendo el texto en español que escribió otra parte
`widget/WidgetFrame.kt:143` · gravedad baja · esfuerzo pequeño

- Qué pasa: `if (rain.startsWith("Nieve")) Sky.SNOW else Sky.RAIN` elige el icono según la frase de `rainSoonText`, y WidgetPainter.kt:481, 564 y 565 acortan con `replace(" las ", " ")`. Además `rainSoonText` y `rainLine` (domain/Summary.kt) repiten la misma regla de cuándo empieza y cuándo para, cada una con su redacción.
- Arreglo propuesto: Que una sola función calcule el episodio (nieve o lluvia, empieza o para, a qué hora) y que de ahí salgan la línea del Resumen, la frase del widget larga y corta y el icono.

### PLAT-16 · Al subir a targetSdk 37, un widget puesto al tamaño máximo podría fallar en pantallas FHD+
`app/build.gradle.kts:45` · gravedad baja · esfuerzo medio

- Qué pasa: `targetSdk = 36`, `compileSdk = 37`. La documentación de Android 17 dice que, con targetSdk 37, un widget que pase de 6 × ancho × alto de pantalla en bytes lanza `IllegalArgumentException` (con 36 solo avisa en el registro). El fondo es una imagen por tamaño con `SizeMode.Exact`. Un 4×2 normal son unos 1,7 MB por tamaño, sin problema. Al tope del XML (530 × 450 dp a 3 px/dp) son unos 8,6 MB por tamaño, unos 17 con dos, frente a un límite de unos 15,5 MB en FHD+. `WeatherWidget` no sobrescribe `onCompositionError`. Lo demás que cambia no molesta aquí. La transparencia de certificados pasa a ser obligatoria y los 8 servidores que usa la app ya la cumplen (mirado hoy con openssl). No hay red local, ni SMS, ni orientación bloqueada, y el instalador abre su pantalla con la app delante.
- Arreglo propuesto: Antes de subir, limitar la suma de píxeles en `paintWidget` (bajar la escala a 2 px/dp en los tamaños grandes) y poner un `onCompositionError` que pinte el diseño mínimo. Luego subir con las pruebas de ColorOS que ya prevé ESTADO.md. No corre prisa, porque la app no está en Play. Si llega el encargo 028, sí.
- **Corrección de la verificación (manda):** El tope de píxeles en `paintWidget` no depende del targetSdk, puede ir en cualquier retoque del widget. Calcularlo con el presupuesto real (6 × ancho × alto de la pantalla, repartido entre los tamaños) y no con un 2 px/dp a ojo. El `onCompositionError` sí es buena red de seguridad.

## Bloque 3 · Icono

### W01 · El icono de la app es una nube sola: el sol está dibujado, pero queda tapado entero por la nube
`app/src/main/res/drawable/ic_launcher_foreground.xml:7` · gravedad alta · esfuerzo pequeño

- Propuesta: Usar el dibujo que el manual ya tiene para El Tiempo, que he pintado en maqueta y se reconoce también a 40 px. Sol de radio 14 en (47,47), con degradado #F8D78A → #EBAF58. Nube crema #FFFCF5 → #EAE2D2, hecha con un rectángulo de 44×13 en (34,63) y tres círculos en (45,65) r 8,5, (58,59) r 12,5 y (70,66) r 8,5. Halo ámbar suave detrás del sol y brillo desde abajo. Para el fondo hay dos opciones, el petróleo claro del manual (#A9C6CE → #5F8C99) o un azul de la familia del widget (#3F7FC4 → #153F80). Recomiendo el azul, porque el sol y la nube destacan más y casa con la app y el widget. Añadir <monochrome> con sol y nube separados por un hueco de 2,5 dp, y usar ese mismo glifo en ic_notification.xml para que barra de estado, lanzador y arranque compartan dibujo. El color de arranque (#56709F en values/colors.xml) pasa a un tono de ese mismo fondo.
- Decisión que cambia: Ninguna de DESIGN.md. Con el fondo azul habría que cambiar la fila de El Tiempo en estilo/iconos.md, que pide petróleo claro.
- **Dirección de arte (manda):** Comprobado en el dibujo, el sol está justo debajo de la nube y no asoma nada. Es la cara de la app en el escritorio y hoy es una nube de catálogo. El dibujo propuesto, con fondo azul y no el petróleo claro del manual, porque la nube crema sobre ese tono queda en 1,8 a 1 y se pierde. Un azul algo más apagado, #3A76B4 a #17406F, para seguir en la familia de la casa. Capa monocroma, y el mismo tono para el fondo de arranque. Como cambia la ficha del manual y la cara pública, que el dueño vea dos versiones antes de cerrarla.

### PLAT-14 · El icono no tiene versión de un solo color para los iconos temáticos
`app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml:2` · gravedad baja · esfuerzo pequeño

- Qué pasa: Solo tiene `background` y `foreground`, falta `<monochrome>`. Según la documentación oficial, sin esa capa el icono sale a todo color entre los temáticos en Android 13 a 16, y desde Android 16 QPR2 el sistema lo tiñe por su cuenta. No vale reutilizar el primer plano tal cual, porque el sol y la nube se fundirían en una sola mancha.
- Arreglo propuesto: Un vector `ic_launcher_monochrome` con la nube y el sol separados por un hueco (la base de `ic_notification.xml` sirve), dentro de la zona segura de 66 dp, y la línea `<monochrome>`.

## Bloque 4 · Sitios

### SIT-02 · Las postales de Sitios se parecen demasiado: nublado, lluvia, nieve y niebla son el mismo gris apagado
`ui/PlaceCard.kt:303` · gravedad alta · esfuerzo medio

- Propuesta: De día, la postal usa el fondo del widget (WidgetBackdrop, ya con contraste medido y con test). Despejado #2265B6 a #15448C, nublado #D3DAE3 a #A9B5C4, niebla #ECE9E4 a #C9C5BF, nieve #F6FAFF a #C6DAEF, lluvia #3B5366 a #1F3041 y tormenta #463566 a #1D1633. Cada fondo trae su tinta, blanca u oscura #151C2B. De noche y al atardecer del sitio se queda la foto de hoy, que casi no lleva velo y luce bien (Tokio). Se añade el icono del cielo a 20 dp delante de «Nublado». La de «Donde estoy» sin permiso baja de 148 a 112 dp y lleva a la derecha una píldora blanca de 40 dp, «Dar permiso», porque ahora es un hueco gris que no dice qué hacer. Sitios y widget pasan a ser familia.
- Decisión que cambia: La de que cada postal enseña el trozo de su foto (010). La tinta oscura en nublado, niebla y nieve amplía a las postales la excepción que hoy solo tiene el widget. No es un tema claro, porque la pantalla sigue oscura.
- **Dirección de arte (manda):** El diagnóstico es bueno, son diez grises. La solución tal cual no, porque la postal de nieve casi blanca y la plateada deslumbran en una pantalla oscura, le quitan el protagonismo a «Donde estoy» y meten a medias el tema claro que está descartado. Misma idea, un color por tipo de tiempo, pero siempre con letra blanca. Despejado, lluvia, tormenta y calor, los del widget tal cual. Nublado #5A6880 a #3C485E, niebla #6A6864 a #484745, nieve en azul hielo #467488 a #2D5268.  Hay que medirlas con el texto secundario. De noche y al atardecer del sitio, la foto de hoy. Icono del cielo de 20 dp junto a la palabra. «Donde estoy» sin permiso, a 112 dp con su píldora «Dar permiso».

### SIT-03 · Una postal puede enseñar una mínima más alta que la temperatura de ahora
`domain/PlaceCards.kt:48` · gravedad media · esfuerzo pequeño

- Propuesta: Usar shownMaxMin también en placeCard, de modo que aquí saldría «-5° · Máx 2° · Mín -5°». De paso, cambiar en las postales el guion por el signo menos tipográfico «−», que a 45 sp tiene el ancho y la altura de las cifras.
- **Dirección de arte (manda):** «−5°» con «Mín −3°» debajo es una contradicción a la vista y el arreglo ya existe en el resto de la app. Como está. El signo menos tipográfico, en toda la app y el widget de una vez, con W04.

### SIT-04 · Sitios mezcla cinco márgenes a la izquierda y da el mejor sitio de la pantalla a borrar
`ui/PlaceCard.kt:140` · gravedad media · esfuerzo pequeño

- Propuesta: Postales a 16 dp y flecha a 16 dp (GlassTopBar.kt:103). En Ajustes y Sitios, los títulos de sección se alinean con el texto de dentro de las tarjetas, a 34 dp, y así quedan solo dos líneas verticales, el canto a 16 y el texto a 34. «Borrar sitios» baja a la línea de «Guardados · 10 de 10», pegado a la derecha, como botón de texto «Borrar» de 14 sp con zona táctil de 48 dp, y cambia a «Terminar» al pulsarlo. Queda junto a lo que afecta y la barra se limpia.
- **Dirección de arte (manda):** Las postales sobresalen 4 dp del buscador y «Borrar sitios» es lo más vistoso tras el título. Se ve en places_full y sobre todo en big_places. Márgenes según la regla de main-14 (canto 16, texto 32, títulos de sección incluidos). «Borrar» baja a la línea de «Guardados» como botón de texto y cambia a «Terminar».

### SIT-05 · El botón de cristal sale con doble borde y, en el diálogo del widget, pegado al blanco
`ui/glass/Buttons.kt:63` · gravedad alta · esfuerzo pequeño

- Propuesta: Pintar relleno y borde en la misma capa, con altura mínima de 48 dp en los dos botones de la casa, para que el blanco y el de cristal midan igual (hoy 44 y 48). El relleno, plano y más callado, blanco al 14 % con borde al 24 %. El degradado del 30 al 13 % parece un botón con relieve de otra época. En BatteryDialog.kt:46-47, «Ahora no» pasa a botón de texto a la izquierda de «Abrir ajustes», los dos en una fila alineada a la derecha, como ya hace el diálogo de la hora.
- **Dirección de arte (manda):** En «Ahora no», «Más» y «Buscar ahora» asoma una segunda píldora. Es un fallo claro, está en cuatro pantallas y se arregla en un fichero. Como está. Relleno plano al 14 % y borde al 24 %, los dos botones de 48 dp y al menos 12 dp entre ellos cuando vayan apilados.

### LET-01 · Con la letra grande se parten palabras, se cortan cifras y desaparece la hora
`ui/AirPollenTiles.kt:105` · gravedad alta · esfuerzo medio

- Propuesta: 1) Aire: elegir el tamaño midiendo la palabra más larga, como ya hace fittedLevelStyle en DaysSheet.kt:245, de 22 a 16 sp y nunca a media palabra. 2) Tira de días: altura mínima de 52 dp en vez de fija. 3) Postal: altura mínima en vez de fija y, desde un 130 % de letra, el nombre en dos líneas a tamaño completo, el cielo y la hora de allí en líneas separadas y «Máx · Mín» en su propia fila abajo. 4) Píldoras de la cabecera en FlowRow centrado, con la segunda debajo si no caben. 5) Una medida común para los iconos que acompañan texto, escrita en sp y pasada a dp, para que 15 dp suban a unos 26.
- Decisión que cambia: El alto fijo de las postales (024).
- **Dirección de arte (manda):** «Razonablement / e buena», el 23 cortado y la hora comida en Sitios son roturas, no gustos. Como está, menos el punto de las píldoras, que desaparecen con main-09. Hacerlo después de main-11 y SIT-02, porque la franja del día y las postales cambian de alto.

## Bloque 5 · Ajustes

### AJU-01 · Ajustes se lee como un informe de estado, y tanto la pantalla como el aviso de versión nueva están escondidos al fondo de la principal
`ui/SettingsScreen.kt:220` · gravedad alta · esfuerzo grande

- Propuesta: Una sola tarjeta de filas de 72 dp, con icono de 24 dp, título de 16 sp, apoyo de 14 sp al 85 % y a la derecha un interruptor o la flecha. 1) «Parte de la mañana» · «Cada día a las 07:30» con su interruptor, y la fila de la hora solo si está encendido. 2) «Inteligencia artificial» · «Claude, funciona» o «Sin clave», que abre su propia pantalla con proveedor, clave, privacidad y gasto. 3) «Refrescos del widget» · «Último a las 13:18». 4) «Versión» · «1.1.0, al día». 5) «Acerca de». Son unos 360 dp y cabe todo sin bajar. Con versión nueva, una tarjeta arriba con el número a 22 sp, tres novedades y un solo botón, «Bajar e instalar · 9,4 MB», sin «Buscar ahora». La entrada pasa a una rueda de 24 dp en la esquina superior derecha de la principal, a 16 dp del borde y a la altura de la flecha de Sitios, con un punto blanco de 8 dp si hay versión nueva. El nombre del sitio reserva 52 dp a cada lado para no chocar.
- Decisión que cambia: El reparto de Ajustes del 024 (la IA que se despliega dentro de su tarjeta) y el sitio de Ajustes y del aviso de versión al pie de la principal.
- **Dirección de arte (manda):** Hoy Ajustes habla de tokens y huecos antes que de decisiones, y el botón más blanco de la pantalla es para algo que ya funciona. Una tarjeta de cinco filas cabe entera y se entiende. La entrada (engranaje y punto) va con main-02. En la pantalla, las cinco filas de 72 dp y la inteligencia artificial en su propia página con proveedor, clave, privacidad y gasto. «Refrescos del widget» lleva a Datos técnicos. El interruptor de versiones beta se va dentro de «Versión». La tarjeta de versión nueva solo sale arriba cuando la hay, con un único botón blanco.

### AJU-02 · Datos técnicos son más de treinta filas iguales, y el hueco sin datos, que es lo que se busca, no se ve
`ui/SettingsScreen.kt:469` · gravedad media · esfuerzo medio

- Propuesta: Una tira de 24 horas de 56 dp de alto en lugar de la lista. Cada refresco es una marca vertical de 2 × 24 dp, blanca si fue bien, más corta y al 50 % si vino de la alarma de respaldo, y con un aro vacío si falló. El hueco mayor de una hora se pinta como un tramo de blanco al 16 % con «3 h 20 min» dentro, y debajo va un eje con 00, 06, 12 y 18 a 11 sp. Como titular, a 22 sp, «Al día desde las 14:22». Después, solo las filas raras (fallos, respaldo, AEMET con datos nuevos) y «Ver los 31 refrescos», que despliega la lista de hoy. El consumo queda en dos líneas de 14 sp, «Hoy 214 de 10.000» y «Este mes 1.046 de 300.000», y la barra solo aparece desde el 50 %.
- **Dirección de arte (manda):** Es verdad que son treinta filas iguales, pero es una pantalla de taller que casi nadie abre y la tira de 24 horas es una pieza nueva para un solo sitio. La versión barata da casi todo. Titular «Al día desde las 14:22», los refrescos seguidos juntos en una fila («De 14:52 a 20:00, cada 30 min, bien»), el hueco como fila propia destacada («3 h 20 min sin dato nuevo, de 11:02 a 14:22») y sin barras de consumo por debajo del 50 %.

### AJU-03 · Acerca de mezcla créditos y enlaces en una lista de once filas iguales, con iconos que dicen otra cosa
`ui/SettingsScreen.kt:575` · gravedad baja · esfuerzo pequeño

- Propuesta: Tres bloques con 16 dp entre ellos. 1) Identidad sin tarjeta, centrada, con el icono a 72 dp, «Tiempo» a 24 sp, la versión y «Trastea Labs · por Álvaro García · Córdoba». 2) Tarjeta «Tiempo es abierto» con cuatro filas de 56 dp, que son Código, Privacidad (candado o escudo), Contar un fallo y Correo, con el dato en segunda línea a 14 sp. 3) Tarjeta «De dónde salen los datos», sin iconos, a dos columnas, con la etiqueta de 96 dp al 85 % y el valor en blanco (Tiempo, Avisos, Aire y polen, Lugares, Luna, Letra), y el texto legal de AEMET entero a 12 sp al pie. El enlace externo, con un vector de Material Symbols (open_in_new) de 18 dp, también en ExternalLink (AiSection.kt:392). Licencias, con la flecha a la derecha.
- **Dirección de arte (manda):** La señal de prohibido en Privacidad, el triángulo de peligro en un crédito y la flechita de otra letra son errores de vocabulario que se ven. Y es donde el icono nuevo luce grande. Como está, sin pasarse. Identidad centrada con el icono nuevo a 72 dp, una tarjeta de enlaces y otra de fuentes en texto, sin iconos. El enlace a AEMET y a Open-Meteo se mantiene. El vector open_in_new, también en los enlaces de Ajustes.

### PLAT-17 · El consejo de batería habla de ColorOS en cualquier móvil
`ui/MainScreen.kt:386` · gravedad baja · esfuerzo pequeño

- Qué pasa: `if (showBatteryTip && state is UiState.Content)` no mira la marca, y el texto es «ColorOS cierra las apps en segundo plano…» (`strings.xml:93`) con pasos propios de ColorOS (línea 97). No hay ninguna consulta de `Build.MANUFACTURER` en `app/src/main`. Pendiente del 022 en ESTADO.md, sigue ahí.
- Arreglo propuesto: Enseñar el texto de ColorOS solo en OPPO, OnePlus y realme. En el resto, un texto neutro con el paso de la ubicación.

## Bloque 6 · Hojas y pregunta

### HOJ-01 · Las cuatro hojas enseñan una tabla con instrucciones, pero no contestan nada
`ui/DaysSheet.kt:79` · gravedad alta · esfuerzo medio

- Propuesta: Mismo esqueleto en las cuatro, con icono y nombre a 16 sp y debajo la respuesta a 24/32, hecha con reglas fijas y los datos de la hoja. «Rachas de hasta 26 km/h, de 15 a 18, del oeste». «Humedad alta de madrugada, 60 %». «Aire desfavorable hoy, mejora el viernes». «Olivo alto hoy, nada el sábado». Viento: fuera el párrafo, y la cabecera de columna dice «viento · racha, km/h». Humedad: columna de 104 dp y etiquetas «Tarde», «Noche», «Madrugada» y «Mañana», en una línea. Aire: cuatro filas de 56 dp, con «Hoy» a la izquierda, «72 · Desfavorable» a la derecha y debajo una barra de 8 dp a todo el ancho con los seis tramos y el punto, y los cortes 20, 40, 60, 80 y 100 una sola vez al pie a 11 sp. Así cabe «Extremadamente desfavorable» sin guiones ni salirse. Polen: una tabla con los días una vez arriba y dos filas, Olivo y Gramíneas, y en cada celda un medidor de tres segmentos de 16 × 6 dp (uno, dos o tres llenos con el color del nivel) y la palabra debajo. Se ahorran unos 100 dp y el nivel se entiende sin color.
- Decisión que cambia: Los medidores de arco y los círculos con planta en las hojas (005). En las fichas de la principal se quedan.
- **Dirección de arte (manda):** Se abre una hoja para saber algo y lo primero que hay es un manual de instrucciones. Una frase grande arriba cambia las cuatro, y en aire arregla de paso el texto que se sale. Como está. La barra del viento se queda igual, solo pierde el párrafo. La escala y los umbrales de aire y polen, al pie en 12 sp y en dos líneas como mucho.

### PRE-01 · En la pregunta a la IA, la respuesta no es la protagonista, y la hoja vacía no ayuda a empezar
`ui/AskSheet.kt:321` · gravedad media · esfuerzo medio

- Propuesta: Respondida: la pregunta arriba, a 14 sp, en una píldora de blanco al 10 % alineada a la derecha. Debajo, la respuesta a 22/30 en peso 500 (16/24 si pasa de 120 letras) y una sola línea al pie, «IA, con la previsión de las 13:20». El título desaparece en ese estado, porque la pregunta ya lo dice. Escribiendo: tres ejemplos en píldoras de 40 dp sobre el campo que lo rellenan al tocar, «¿Puedo tender mañana?», «¿Llevo paraguas?» y «¿Cuándo refresca?», y el contador solo desde 160 letras. Fallo: icono blanco y «Con estos datos no puedo asegurarlo. Prueba con una hora o un día concretos.» Los dos botones de ask_fail están bien y se quedan.
- **Dirección de arte (manda):** La respuesta a 16 sp queda por debajo del título de la hoja, que ya no hace falta. Los ejemplos ayudan de verdad a quien no sabe qué preguntar. Respuesta a 22/30 y la pregunta encima en 14, alineada a la izquierda como un antetítulo y sin burbuja, porque esto no es un chat. Una sola línea al pie con la hora. Tres ejemplos en píldoras que rellenan el campo. Contador desde 160 letras. El fallo sin amarillo y diciendo qué probar.

### PLAT-02 · Con letra grande, las hojas de viento, humedad y avisos y la franja del día parten palabras o cortan texto, porque llevan medidas fijas
`ui/HourlySheet.kt:164` · gravedad media · esfuerzo medio

- Qué pasa: `HourColumn = 52.dp`, `PartColumn = 84.dp`, `HumidityText = 70.dp`, `width(70.dp)` y `width(48.dp)` (líneas 162, 164, 174, 179, 240, 244 y 276) no crecen con la letra, al contrario que en `DailyList`. A 200 %, «Madrugada» pide unos 130 dp y tiene 84, y «14 · 28» unos 84 y tiene 70. Lo mismo en `WarningSheet.kt`, en `Field`, con la etiqueta a `width(96.dp)` («Probabilidad» no cabe), y en `day/DayPage.kt:112` con `BandHeight = 196.dp`. Esta última ya estaba en Pendiente de ESTADO.md (del 019) y sigue igual. Calculado, no visto en pantalla.
- Arreglo propuesto: En las hojas, multiplicar esos anchos por la escala de letra como en `DailyList` y, si no caben, poner la etiqueta encima del valor. En la franja, cambiar `height(196.dp)` por `heightIn(min = 196.dp)`. Test a 360 dp y 2f de las tres.
- **Corrección de la verificación (manda):** En las hojas, mejor que multiplicar anchos, poner la etiqueta encima del valor cuando `fontScale` pase de 1,15, porque a 360 dp la fila ya va justa. En la franja, `heightIn(min = 196.dp)` solo no vale. La fecha quedaría pegada al borde de arriba, donde el oscurecido es casi cero (`bandShadeAt` empieza entre el 5 y el 30 % del alto), y sobre nubes claras no se leería. Hay que añadir unos 14 dp de margen arriba y empezar el oscurecido desde arriba cuando la franja crezca. Incluir también `ModelsSection.kt:219` (52 dp fijos para los mm).

### PLAT-06 · TalkBack se queda callado cuando llega la respuesta de la IA, falla una pregunta o acaba la prueba de la clave
`ui/AskSheet.kt:318` · gravedad media · esfuerzo pequeño

- Qué pasa: En toda la app solo hay un `liveRegion`, en `UpdateSection.kt:294`. No lo llevan «ask_working», «ask_answer» ni el fallo en `AskSheet`, ni «ai_testing» y «ai_test_result» en `AiSection.kt:217-243`, ni `StatusBanner.kt` («Actualizando…», «Sin conexión»). La guía oficial de Compose pide `LiveRegionMode.Polite` para contenido que cambia solo.
- Arreglo propuesto: `Modifier.semantics { liveRegion = LiveRegionMode.Polite }` en el contenedor de estado de `AskSheet`, en el resultado de la prueba de `AiSection` y en `StatusBanner`. No ponerlo en porcentajes de descarga.
- **Corrección de la verificación (manda):** En `AskSheet`, no ponerlo en la columna que contiene el campo de escribir, porque el contador cambia con cada letra y TalkBack lo leería todo a cada pulsación. Ponerlo en un contenedor que envuelva solo Contestando, Respuesta y Fallo, y que sea el mismo en los tres. En `AiSection`, en un contenedor que esté siempre y dentro del cual aparezca «Probando…» o el resultado.

### PLAT-18 · Faltan títulos para saltar de sección con TalkBack en Sitios y en las hojas
`ui/PlacesScreen.kt:198` · gravedad baja · esfuerzo pequeño

- Qué pasa: `heading()` está en tarjetas, Ajustes y barra superior, pero no en «Guardados» (`PlacesScreen.kt:198`), los grupos de la búsqueda (`PlaceSearchUi.kt:141`) ni los títulos de las hojas (`HourlySheet.kt:131`, `DaysSheet.kt:166`, `AskSheet.kt:141`, `DeleteSheet.kt:84`, `WarningSheet.kt`).
- Arreglo propuesto: Añadir `Modifier.semantics { heading() }` en esos títulos.

## Bloques 7 y 8 · Tablet y remates

### TAB-01 · En la tablet todo es el móvil estirado a 1.280 dp, con tarjetas vacías y controles a un metro de su texto
`ui/MainScreen.kt:522` · gravedad media · esfuerzo grande

- Propuesta: Desde 840 dp, dos columnas dentro de 1.200 dp, con 24 de margen y 24 entre ellas. A la izquierda, fija, 400 dp con el sitio, la cifra, el resumen con sus avisos y la pregunta. A la derecha, con desplazamiento, las 24 horas, los 10 días y las fichas de dos en dos. Al tocar un día, la ventana del día entra en esa columna derecha, con su flecha de volver, y la cifra de la izquierda no se pierde. Sitios pasa a rejilla de columnas de 320 dp como mínimo (tres aquí), con «Donde estoy» ocupando la fila. Ajustes, Datos técnicos y Acerca de, centrados a 640 dp. De 600 a 840 dp, una columna centrada de 640. Sale con BoxWithConstraints, sin dependencias. Si se hace por partes, primero los anchos máximos de 640 y la rejilla de Sitios, que son un día corto y ya cambian mucho.
- **Dirección de arte (manda):** En tab_main una frase ocupa la esquina de una tarjeta de más de un metro de aire, y en tab_settings el interruptor está en la otra punta de su texto. El dueño mira mucho la tablet y ya estaba apuntado como pendiente. En dos partes. Ahora, ancho máximo de 640 dp centrado en Ajustes, Acerca de, Datos técnicos y hojas, y Sitios en rejilla de columnas de 320. La principal en dos columnas (sitio, cifra y resumen fijos a la izquierda, lo demás a la derecha) solo cuando la del móvil esté cerrada, para no hacerla dos veces.

### PLAT-04 · En tablet, plegable abierto u horizontal todo se estira de lado a lado, porque ninguna pantalla tiene ancho máximo
`ui/MainScreen.kt:523` · gravedad media · esfuerzo medio

- Qué pasa: La `Column` de `ContentScreen` va con `fillMaxSize().verticalScroll(scroll).padding(16)` sin tope, igual que `SettingsScreen.kt:203-207` y `309-311` y `PlacesScreen.kt:176`. No hay ningún `widthIn(max=…)` de pantalla en `ui/`. Es lo pendiente de ESTADO.md (del 024) y sigue ahí. El manifiesto está bien, no limita orientación ni tamaño. Las hojas de M3 ya se limitan solas a 640 dp. Además las fotos son de 1080 × 2400, y en una pantalla apaisada se amplían más de dos veces y solo se ve la franja de arriba.
- Arreglo propuesto: Un único contenedor centrado con `widthIn(max = 640.dp)` para la principal, Ajustes y Sitios, dejando el fondo a pantalla completa. Dos columnas, solo si algún día hay demanda. Capturas a 800 y 1280 dp.
- **Corrección de la verificación (manda):** El tope va en la columna de dentro, no en la que se desplaza, para que se pueda arrastrar también desde los lados. La barra de cristal sigue a todo el ancho. Aplicarlo también a los mensajes, el esqueleto y el buscador, que si no se quedan estirados.

### W02 · El README enseña un widget que ya no existe, con una franja azul cortada que parece un fallo
`README.md:21` · gravedad alta · esfuerzo pequeño

- Propuesta: Rehacer las tres con la demo de ahora. 1) Principal con sol templado. 2) Un escritorio limpio con el 4×2 con lluvia y debajo un 4×1 de noche con la luna, para que se vea que el fondo cambia con el tiempo. 3) En vez de Ajustes, la ventana del día o la principal de noche con la luna real. Todas a 1080 px de ancho y mostradas a 270, porque hoy miden 450 px y salen blandas en pantallas densas. Apuntar en DESIGN.md que se rehacen cuando cambie el aspecto del widget o de la principal.
- **Dirección de arte (manda):** La captura del widget enseña una banda azul entre dos bloques negros que ya no existe. Es lo primero que ve quien llega y vende peor que el producto. La última de la lista, con todo lo demás ya hecho. Si no, hay que repetirla.

### REN-01 · El perfil que acelera los primeros usos de la app está caducado y no cubre la app de verdad, solo la demo con lluvia
`benchmark/src/main/java/com/trastealabs/tiempo/benchmark/BaselineProfileGenerator.kt:21` · gravedad baja · esfuerzo medio

- Qué pasa: El generador solo hace `startActivityAndWait(demoIntent())` y desplaza, con `includeInStartupProfile = false`. He contado las reglas de `app/src/main/generated/baselineProfiles/baseline-prof.txt` (único commit, 26-11). Hay 0 de MainActivity, MainViewModel, Ajustes, Sitios, `ui/day`, el pintor del widget y la luna, y 107 de clases de la demo que no existen en la release. Además he comparado las firmas con las clases compiladas el 30-11 usando javap. De 1.526 reglas propias, quitando la demo y las lambdas sintéticas, 423 ya no casan con ningún método. Entre ellas están las más importantes, que son `MainScreen`, `MainState`, `ContentScreen`, `HourlyChart`, `HourColumn`, `GlassCard` y `WeatherCards`. La regla de `MainScreen` no lleva `AskState`, `UpdateState` ni `SettingsPanel`, y ART descarta sin avisar una regla que no casa. Ya estaba caducado el día de la 1.0.0, con 408 sin casar en las clases de la release del 26-11.
- Arreglo propuesto: Ampliar el generador en el emulador. 1) Dejar un `snapshot.json` inventado desde la demo y arrancar MainActivity. 2) Desplazar y abrir la ventana del día, Ajustes y Sitios. 3) Repetir con FOG, NIGHT_CLEAR y SUN_MILD. 4) Repintar un widget con DemoReceiver. 5) Poner `includeInStartupProfile = true` solo en el arranque. Regenerar con `sh tools/bench.sh perfil` antes de cada estable. Un test o un paso de `publicar.sh` puede avisar si la regla de `MainScreen` no casa con la firma actual. Medir antes y después con `sh tools/medir.sh arranque` (abre MainActivity) y `sh tools/bench.sh arranque` y `desplazar`, por cable y recién instalada.
- **Corrección de la verificación (manda):** Regenerar el perfil con dos recorridos, uno de arranque real y otro que pase por Ajustes, Sitios y un día. Poner solo includeInStartupProfile = true no serviría, porque tools/bench.sh:83 coge el primer *baseline-prof.txt e ignora el de arranque. El script tiene que juntar los perfiles y copiar también startup-prof.txt. El mejor momento es antes de publicar en Play (028), que es donde se notaría desde la instalación.

### REN-09 · Las medidas de rendimiento miran la demo y no la app real, y no hay ninguna desde el 15 de noviembre
`benchmark/src/main/java/com/trastealabs/tiempo/benchmark/StartupBenchmark.kt:44` · gravedad baja · esfuerzo pequeño

- Qué pasa: `startActivityAndWait(demoIntent())` abre la demo con lluvia, que entra ya con datos y no pasa por leer `snapshot.json`, el ViewModel ni la foto de nubes. `medir.sh arranque` (línea 84) sí abre MainActivity, pero `am start -W` da el primer fotograma, que es el velo y no el tiempo. No hay ningún `reportFullyDrawn` ni `ReportDrawnWhen` en el código. `medir.sh memoria` (línea 331) también usa la demo, así que los 121,8 MB no incluyen la lista de lugares. Ni el bench ni `desplazar` pasan por la niebla o el sol. La última línea de `tools/medidas.log` es del 15-11, anterior a los encargos 018 a 026.
- Arreglo propuesto: Poner `ReportDrawnWhen { state !is UiState.Loading }` en MainActivity, que viene con activity-compose. Añadir al benchmark un arranque de MainActivity con datos inventados y sacar `timeToFullDisplayMs` en `bench.sh`. Añadir la escena como argumento en `desplazar` y `arranque`, y la opción de medir la memoria con MainActivity. Hacer una pasada de referencia en el OPPO por cable antes de tocar nada de esta lista.
- **Corrección de la verificación (manda):** Añadir ReportDrawnWhen y medir MainActivity solo en la versión .dev y con datos inventados, que no contradice la decisión del 012. Conviene medir también sin el perfil compilado, porque hoy el bench mide el mejor caso y no el de quien instala desde GitHub.
