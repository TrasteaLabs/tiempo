# 031 · Entrega

2026-12-24 · en `main` (`17a7ea2`) · vuelta atrás: etiqueta `antes-031`

## Qué hace ahora
- **Widget.** La cifra, el cielo de ahora y la frase van juntos a la izquierda. La fila tiene seis horas, así que «Lluvia a las 16:00» casi siempre se ve también abajo. De noche el fondo es siempre oscuro, con la luna de verdad. Los avisos salen con nombre corto y nunca partidos.
- **Icono.** El sol asoma detrás de la nube, también con los iconos temáticos.
- **Sitios.** Cada tarjeta lleva el color de su tiempo. «Borrar» está junto a «Guardados».
- **Ajustes.** Cabe en una pantalla. La inteligencia artificial y la versión tienen su página, y los ratos sin dato nuevo se ven a la vista.
- **Hojas** de viento, humedad, aire y polen. Contestan arriba con una frase y debajo va la tabla. En la pregunta a la inteligencia artificial, la respuesta va en grande.
- **Tablet.** Nada se estira. La principal y Ajustes van centrados y Sitios, en columnas.

## Cómo verlo
1. En la app Tiempo con las betas encendidas, Ajustes, «Buscar ahora», e instalar la beta nueva de la 1.2.0.

Capturas (demo), en esta carpeta: `captura-widget.webp`, `captura-sitios.webp`, `captura-viento.webp`, `captura-ajustes.webp`, `captura-tablet.webp`.

## Comprobado
- `check` final en la rama, sin caché y con el emulador cerrado: `BUILD SUCCESSFUL in 3m 1s`, 1795 tests, 0 fallos. La versión de publicación compila con el perfil nuevo.
- Hoja de contactos del widget, mirada entera, en 9 tamaños y con todas las situaciones del plan.
- En el emulador: widget puesto en 4×3, 4×2, 4×1, 3×1 y 2×1, de día y de noche (niebla y nieve de noche, solo en la hoja de contactos), icono con y sin temáticos, Sitios con diez y sin ninguno, Ajustes con clave inventada y sin ella, versión nueva, las cuatro hojas, letra al 200 % y tamaño de tablet.
- Impeccable `critique`: 33 de 40, sin nada grave.
- Revisión: sin bloqueantes. Dos importantes, los dos en `tools/bench.sh` (juntaba perfiles viejos y podía usar el emulador de otro proyecto), y siete menores. Arreglados todos. Lo que más se nota es que con lluvia que aún no cae el widget enseña el cielo de ahora y no una nube de lluvia.

## Pendiente
- Del usuario: mirar el widget al sol y de noche, y el icono en su escritorio (en `ESTADO.md`).
- En el móvil real: el widget y el icono con ColorOS. Y medir el arranque con el perfil nuevo, por cable, `sh tools/bench.sh arranque <etiqueta> app` y lo mismo con `sinperfil`. Las medidas del emulador no valen, así que no se sabe cuánto gana.
- Para más adelante:
  - La orden que genera el perfil conviene repetirla antes de publicar en Play (028) o si cambia mucho la principal.
  - En la tablet, el título de Sitios y Ajustes se queda a la izquierda del todo y el contenido, centrado.

## Decisiones tomadas por el camino
- Widget. En el 4×1 y el 3×1 la hora solo sale si el dato es viejo. «Poco nuboso» cuando no cabe el nombre entero. Con −12° la cifra baja de tamaño en el 4×1. Con luna nueva se pone el creciente, porque la real no se vería. El brillo del fondo de calor baja un poco para que se lea la letra.
- Si la lluvia aún no cae y no cabe todo, se quita el máx y mín antes que el cielo de ahora.
- Ajustes. Un hueco es más de 1 h sin dato nuevo, y los refrescos seguidos se agrupan. La barra de gasto solo sale desde el 50 %.
- Tablet. Sitios llega a 1.200 dp (tres columnas) y lo demás a 640.
- El perfil se graba con dos recorridos, abrir la app y pasar por Ajustes, Sitios y un día. Sin las demás escenas de la propuesta.
- Los bloques 7 y 8 no se delegaron. Los dos tocaban código recién escrito.

## Quién hizo qué
| Bloque | Quién | Modelo |
|---|---|---|
| 1 a 8 | construcción | Opus |
| Revisión, una vuelta | revisor | Opus |

Reparto por modelo (de `consumo.py`): Opus 100 % (90 construcción, 10 revisión) · Uso semanal: 6 % → 11 %

## Para la casa
- Compilar con el emulador abierto deja el PC sin memoria («Recursos insuficientes en el sistema»), y no es un fallo del código. Se compila con él cerrado y se abre después. Ojo, un commit entre medias cambia el número de versión y obliga a recompilar.
- Un `check` de 15 segundos con todos los tests en verde es la caché. Para el que cuenta, `--no-build-cache`.
