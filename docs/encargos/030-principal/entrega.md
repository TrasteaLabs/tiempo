# 030 · Entrega

2026-12-24 · en `main` (`cf4599a`) · vuelta atrás: etiqueta `antes-030`

## Qué hace ahora
- Las tarjetas de día son azul pizarra, añil en las fotos doradas y ciruela con calor fuerte. Nada se corta arriba ni abajo, el contenido pasa por detrás de las barras.
- Ajustes está arriba a la derecha. Al bajar se queda una barra con el sitio, la temperatura (toca y vuelve arriba) y Ajustes. Con versión nueva, un punto blanco en el engranaje.
- El resumen contesta primero a hoy («Sin lluvia hasta el sábado. Hoy, hasta 26° hacia las 16:00»). Con varios avisos, el más grave va en grande y los demás en filas.
- Los días llevan su número, sin anillos ni rayas, y una sola marca donde la previsión deja de ser segura.
- La ventana de un día cuenta cada cosa una vez, y «Modelos» es una frase y una gráfica.
- Tocar el widget deja la principal arriba del todo (pendiente del 029).

## Cómo verlo
1. En la app Tiempo con las betas encendidas, Ajustes, «Buscar ahora», e instalar la beta nueva de la 1.2.0.

Capturas (demo), en esta carpeta: `principal.webp`, `al-bajar.webp`, `avisos.webp`, `dia.webp`.

## Comprobado
- `check` antes de fusionar: 1738 tests, 0 fallos, 3 saltados, y lint `BUILD SUCCESSFUL`. Los tests de ese último commit van en tres tandas (722 + 520 + 496) porque el PC no tenía memoria para pasarlos de una vez. El commit anterior sí pasó entero (`BUILD SUCCESSFUL in 3m 45s`).
- Contraste medido en las 14 fotos, 4,62:1 en el peor punto.
- En el emulador: las 14 escenas a 448 dp con letra normal. A 360 dp y con letra al 130 y al 200 %, una muestra de escenas y no todas las combinaciones. La ventana del día en las dos anchuras. «Sin conexión», solo en tests.
- Desplazamiento en el emulador, antes y después: mediana 18 ms en los dos, fotogramas lentos del 10 al 15 % antes y del 10 al 14 % ahora. La barra se queda con cristal.
- Impeccable `critique`: sin nada grave. De esa pasada salieron «Humedad» partida con letra al 200 % y una frase de noche que no decía nada, las dos arregladas.
- Revisión, primera vuelta: un bloqueante (hoy mezclaba «el resto del día» con la lluvia de todo el día) y tres importantes (los milímetros largos se cortaban, «Para de llover» con una sola hora seca, «Sin lluvia» con gotas antes). Arreglados. Segunda vuelta: lista, con cinco menores, tres arreglados.

## Pendiente
- Del usuario: mirar la beta unos días, de día y de noche (en `ESTADO.md`).
- En el móvil real: cómo se siente la barra al bajar.
- Para más adelante:
  - Con nieve muy floja, la frase del día habla de «poca lluvia».
  - «Para de llover a las 12:00» puede quedar encima de una gráfica que aún enseña 0,1 mm (moja desde 0,2).
  - Con el lector de pantalla, al retroceder, el elemento enfocado puede quedar debajo de la barra. Y si la fecha cambia por la píldora de «Sin conexión», la barra puede entrar unos puntos antes o después. Las dos, deducidas del código y sin probar.
  - Un día sin horas deja vacía la tarjeta «Hora a hora».

## Decisiones tomadas por el camino
- Fuera las gotas de lluvia sobre las tarjetas (`RainOnGlass.kt`).
- El widget usa la misma regla de cuándo para la lluvia, para no contradecir a la app. Su aspecto no cambia.
- Viento y humedad van uno debajo del otro desde el 160 % de letra.
- Los tests tienen 1 GB de memoria, porque con los 512 MB de fábrica se quedaban sin ella.
- El bloque 6 no se delegó. Era una función de la demo.

## Quién hizo qué
| Bloque | Quién | Modelo |
|---|---|---|
| 1 a 6 | construcción | Opus |
| Revisión, dos vueltas | revisor | Opus |

Reparto por modelo (de `consumo.py`): Opus 100 % (92 construcción, 8 revisión) · Uso semanal: 56 % → 3 % (la semana se reinició entre medias)

## Para la casa
- El emulador se caía a los pocos minutos (código 139). Con `-gpu host -feature -Vulkan,-GuestAngle` va estable y rápido. Quise apuntarlo en `CLAUDE.md` y el control automático no dejó.
- `git merge` no acepta `-F -`. Encadenado con `;`, el fallo no paró la orden y se borró la rama antes de fusionar. Se recuperó por su hash, sin pérdida. Fusionar, subir y borrar van con `&&`.
- Dos emuladores de otro proyecto dejan el PC con 40 MB libres y dan cientos de rojos falsos.
