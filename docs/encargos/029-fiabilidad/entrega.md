# 029 · Entrega

2026-12-23 · en `main` (`4f5e8d9`) · vuelta atrás: etiqueta `antes-029`

## Qué hace ahora
- Tocar el widget o la notificación de la mañana lleva siempre a «donde estoy», aunque la app estuviera en Ajustes, en Sitios o en un día.
- Sin permiso de ubicación, o con ella apagada, la app actualiza el último sitio y dice por qué («Ubicación apagada · tiempo de Madrid»).
- La previsión se guarda y se enseña en cuanto llega, sin esperar a AEMET. No se descarga dos veces lo mismo ni se vuelve a cargar la lista de lugares para el mismo sitio.
- Al abrir en frío sale directamente el cielo que toca, y tarda lo mismo que antes.
- Al pegar una clave de la inteligencia artificial se prueba en el momento, y el tope de gasto se dice por su nombre. El parte de la mañana no se repite el mismo día.
- Al cambiar de móvil viajan solo los sitios guardados y la hora del parte.

## Cómo verlo
1. En la app Tiempo con las betas encendidas, Ajustes, «Buscar ahora», e instalar la 1.2.0.
2. Dejar abierto Ajustes o un día, salir al escritorio y tocar el widget.

Capturas (demo): `noche.png` y `widget.png`, en esta carpeta.

## Comprobado
- `check` antes de fusionar (`:buildSrc:test lintDebug testDebugUnitTest`): `BUILD SUCCESSFUL in 5m 6s`, 1708 tests, 0 fallos, 3 saltados.
- En el emulador: tocar el widget de verdad con Ajustes abierto, y la misma orden con Sitios y con un día, también girado. Girar con un día abierto no lo cierra. Modo avión, ubicación apagada, hojas, selector de hora y barra de Ajustes con Material 3 1.5.0, y el widget con la versión optimizada. Con una hoja abierta, el lector de pantalla ya no encuentra la principal detrás. Luna y estrellas iguales que antes (0,02 % de diferencia).
- Arranque en frío optimizado, en segundos de azul liso (tres pasadas de la de antes, cuatro de la nueva): noche 0,49–0,62 antes y 0,51–0,77 ahora; niebla 0,53–0,60 antes y 0,40–0,95 ahora. Las pasadas de la nueva y las de antes no se alternaron y el PC iba justo de memoria, así que vale para decir que no se nota, no para afinar más.
- Revisión: lista, sin bloqueantes. Arreglados dos fallos importantes, que eran que dar el permiso de ubicación a mitad de un refresco podía no hacer nada, y que en la costa un aviso perdido en segundo plano seguía sin salir al abrir la app. También tres menores (instalar una versión que ya no era la ofrecida, un parte en cola que llamaba al proveedor anterior y un cambio de `check.yml` que en `main` no pasaba el check).
- GitHub: los `check` rojos de la rama eran un 429 de Maven al bajar Robolectric. Ahora se guarda entre ejecuciones. La segunda ejecución ya no lo baja.

## Pendiente
- Del usuario: usar la beta unos días y decidir lo de las dependencias (en `ESTADO.md`).
- En el OPPO, porque el emulador no lo ve: refresco del widget y notificación de la mañana con ColorOS, y cómo se siente el arranque.
- Solo en tests: Android 12 (no hay imagen en este PC; afecta al permiso de alarmas exactas), el traspaso real entre dos móviles, la instalación de una actualización cancelada, los topes de gasto de Claude, el almacenamiento lleno, el permiso dado a mitad de un refresco y el aviso de la costa.
- Para más adelante:
  - Cada arranque del proceso pone la alarma de respaldo a 30 min desde ese momento y no desde el último dato. En el peor caso, con ColorOS y si tampoco corre el trabajo periódico, el dato llegaría a unos 77 min. Ya pasaba antes. No se ha tocado porque un error ahí deja el widget sin refrescar.
  - Tocar el widget deja la principal desplazada donde estaba; podría subir al principio (encaja en el 030).
  - Comentarios viejos en `MainScreen.kt` («el cielo se para») y `WeatherWidgetTest.kt` («tres tamaños»), y `baseline-prof.txt` nombra una clase que ya no existe. Sin efecto.

## Decisiones tomadas por el camino
- Segundo plano: no se vuelve a descargar si el dato tiene menos de 10 min, y la alarma siguiente se cuenta desde ese dato.
- Sin permiso «todo el tiempo», el segundo plano sigue buscando los avisos con la posición redondeada. Al abrir la app se repite con la exacta, de la que solo se guarda si se usó o no.
- El arranque espera a la foto, la luz y la luna un máximo de 1,5 s.
- Al pegar una clave se pide el parte aunque el guardado valga, dentro del tope diario.
- En `main`, un cambio solo de documentos ya no pasa el `check`. Dependabot propone una vez al mes, todo junto.

## Quién hizo qué
| Bloque | Quién | Modelo |
|---|---|---|
| 1 a 5 | construcción | Opus |
| 6: flujos, versiones, nombre del APK, almacenes, sangría | construcción | Opus |
| 6: código sin uso, copias repetidas, demo, prueba de las hojas | rutinario | Sonnet |
| Revisión | revisor | Opus |

Reparto por modelo (de `consumo.py`): Opus 96 % (86 construcción, 10 revisión), Sonnet 4 % · Uso semanal: 53 % → 55 %

## Para la casa
- El aviso automático que pasa el `check` al acabar un turno choca con un `gradlew` en segundo plano, y los dos corrompen la caché de Kotlin. Con ese aviso puesto, no se cierra turno con Gradle en marcha.
- Para probar el toque del widget con `adb` hacen falta sus mismas opciones (`-f 0x34000000`); sin ellas la app no recibe la orden y parece un fallo.
- Dos proyectos Android a la vez agotan la memoria del PC y dan rojos falsos («Recursos insuficientes en el sistema»).
