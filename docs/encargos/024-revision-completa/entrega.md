# 024 · Entrega

29-11-2026 · en `main` (ef3854b) · vuelta atrás: etiqueta `antes-024` · versión 1.1.0

## Qué hace ahora
- **Pantallas (A).** Todo lo que parece botón abre algo: las 24 h, cada hora y la fila de hoy llevan a su día, el sol y la luna a hoy, viento y humedad a su hoja. Ajustes está ordenado y se abre en cualquier estado, con «Datos técnicos» y «Acerca de» en pantallas propias. Las cifras y textos coinciden en todas partes: la misma máxima, el mismo umbral de lluvia y frases del «resto del día». Se arregló lo que se veía mal: iconos de la barra, el pie, «ahora» encima del «12», el morado del reloj, los nombres largos y el hueco en 24 h sin lluvia. TalkBack lee cada bloque como una frase.
- **Fondo (B).** El widget y la notificación no enseñan un dato viejo como si fuera de ahora: la píldora gris lleva la hora del dato. Un fallo de red o de disco ya no tumba el refresco ni pisa los sitios guardados. Las cifras bajo cero se comprueban con su signo en el parte de la IA. Sin el `digest` de GitHub no se baja ninguna versión.

## Cómo verlo
1. La demo: `adb shell am start -S -n com.trastealabs.tiempo.dev/com.trastealabs.tiempo.demo.DemoActivity --es scene STORM --es badge WARNING`. Toca cada ficha y abre Ajustes.
2. Widget con dato viejo: `am broadcast … DemoReceiver --ei age 400` (o `1200` para «ayer»).

Capturas: `A-principal.png`, `A-dia.png`, `A-ajustes.png`, `widget-dato-6h.png`, `widget-dato-ayer.png`

## Comprobado
- `check`: BUILD SUCCESSFUL en la rama A antes de fusionar y en `main` después: 1609 tests, 0 fallos.
- Emulador (A, PersonalOS, demo):
  - Tabla de toques: aviso, hora, fila de hoy, viento, humedad, sol y aire abren algo; ninguno se queda en «nada».
  - Barra de noche con iconos claros.
  - «ahora» a las 00:20 y sol con puesta pasada medianoche.
  - Ajustes sin datos, Datos técnicos y Acerca de.
  - Sitios y el día con letra a 1,3.
- Emulador (B): widget 4×2 con dato de 6 h y de ayer.
- Impeccable `audit` de Ajustes: 18/20, sin nada grave.
- Revisión A: LISTO, sin bloqueantes. Arreglados:
  - la máxima de hoy no coincidía entre cabecera, lista y día;
  - «Sin más lluvia» salía con un 40 % esta tarde (ahora dice «Puede caer algo de lluvia hoy»);
  - el espacio duro no unía «°c» en minúscula;
  - viento y humedad se anunciaban como «encabezado».
- Revisión B: dos vueltas; lo arreglado está en el historial (avisos bajo cero a la IA, lista de sitios rota, digest, null de lluvia y tramos «12:00-14 h»).

## Pendiente
- Del usuario: visto bueno a `saved_places.json.roto`. Una lista de sitios ilegible se aparta con ese nombre y se sigue con la lista vacía. Toca la lista de datos guardados de `CLAUDE.md`: si es que sí, se añade allí; si es que no, se quita `setAside`.
- En el móvil real:
  - Que el widget pase a la píldora gris sin red con ColorOS.
  - El atrás predictivo y «Quitar animaciones» en las pantallas nuevas.
  - Con `installPerf`, si al arrancar en frío se nota el desenfoque de Ajustes. En el emulador la debug dio ANR con `SecondaryBackdrop.boxBlur` en el hilo principal.
- Para más adelante:
  - El desenfoque de `SecondaryBackdrop` fuera del hilo principal.
  - Ancho máximo de Ajustes en tableta y apaisado.
  - El «%» de la «Probabilidad» del aviso puede quedarse solo en la línea de abajo.
  - Tras un fallo sin digest, si la siguiente comprobación sí trae digest, sigue el error viejo hasta reintentar (`Updater.kt:263`).
  - Una salida de sol o luna pasadas las 23:30 se sale 5 dp de la línea.
  - El redondeo de la costa en `AemetClient.kt:174`.
  - La carpeta `C:\Users\alvar\wa-024a` (y `wa-024b`) quedan en disco: se pueden borrar a mano.

## Decisiones tomadas por el camino
- **Ajustes:**
  - Elegir un proveedor de IA sin clave no quita el que funciona.
  - «Datos técnicos» y «Acerca de» vuelven a Ajustes con atrás.
  - Las fuentes (CAMS, GeoNames, NASA) se nombran solo en Acerca de. El pie de la principal es corto y entero enlace a Open-Meteo.
- **Textos:**
  - La humedad del día se da por partes del día.
  - Lluvia: un solo umbral (20 % o 0,05 mm) en la lista, el día y el resumen.
  - «medianoche» en lugar de «00:00».
  - Espacio duro entre cifra y unidad en los avisos.
  - «Igual que ayer» va sin icono.
  - La píldora de fiabilidad lleva el nivel escrito: el anillo suelto parecía una carga.
- **Medidas:**
  - Tarjetas de radio 28 y márgenes laterales de 16.
  - Nombres largos en Sitios hasta 13 sp: con letra a 1,3, 16 sp seguía cortando.
  - Sin lluvia en 24 h, las horas son 32 dp más bajas.
- **Fondo (B):**
  - Un dato es viejo a partir de 90 min.
  - Un null de lluvia quita esa hora o ese día.
  - Guardar con la lista ilegible falla en silencio.

## Quién hizo qué
| Bloque | Quién | Modelo |
|---|---|---|
| A1 toques · A2 Ajustes · A3 textos · A4 lo que se ve mal | construcción | Opus |
| A5 accesibilidad | rutinario | Sonnet |
| B1 widget · B2 datos y red · B3 IA y actualizador | construcción | Opus |
| Revisión A (1 vuelta) · B (2 vueltas) | revisor | Opus |

Reparto por modelo (de `consumo.py`, 2 días, las dos partes): Opus 77 %, subagentes Opus 20 %, Sonnet 4 % · Uso semanal: 84 % → 0 % al cerrar (la semana se reinició durante el encargo; B cerró con 89 %).

## Para la casa
- Un apagón cortó la sesión A con los arreglos de la revisión sin commit; estaban en disco y no se perdió nada.
- `git worktree remove` falla en Windows mientras el daemon de Gradle tiene ficheros abiertos: hay que hacer `./gradlew --stop` antes.
