#!/bin/sh
# Macrobenchmark del encargo 012 (Cristal 1.3, «Medir»): arranque en frío y desplazar la principal de la demo.
#
# Uso (Git Bash, desde la raíz del repo):
#   sh tools/bench.sh arranque    # M1: timeToInitialDisplayMs, 10 iteraciones, en el OPPO por cable
#   sh tools/bench.sh desplazar   # M2: frameOverrunMs P50 y P90, en el OPPO por cable
#   sh tools/bench.sh perfil      # genera el perfil de base y el de arranque: SOLO en el emulador (app/src/main/generated/baselineProfiles)
#
# Detrás, la etiqueta para tools/medidas.log y lo que se quiera de esto (031, REN-09), en cualquier orden:
#   FOG, NIGHT_CLEAR, SUN_MILD…   la escena de la demo (sin decir nada, RAIN)
#   app                           (arranque) MainActivity con datos inventados en vez de la demo: da también timeToFullDisplayMs.
#                                 Sustituye la previsión guardada de «Tiempo dev» por la inventada; la app de uso diario no se toca.
#   sinperfil                     sin nada compilado, como recién instalada desde GitHub (Android 14 o más)
#   Por ejemplo: sh tools/bench.sh arranque D1 app sinperfil
#
# Instala con `adb install -r` (encima de lo que haya, misma clave de debug: no borra datos) y lanza con `am instrument`.
# NUNCA connectedAndroidTest (desinstala la app al acabar y se llevaría los sitios guardados), ni pm clear, ni uninstall.
# Se niega si ve una conexión inalámbrica (`IP:puerto`, `_adb-tls`) en `adb devices`, salvo en `perfil`, que exige el emulador.
# El perfil de base se copia a app/src/main/generated/baselineProfiles/baseline-prof.txt (va al repo).
# Para probar el propio script en el emulador: BENCH_TARGET=emulator sh tools/bench.sh arranque
# Los JSON salen en build/bench/; cada medida se añade a tools/medidas.log (no se versiona).

export MSYS_NO_PATHCONV=1 PYTHONIOENCODING=utf-8
WHAT="$1"
TAG="${2:--}"
PY=python
PKG=com.trastealabs.tiempo.dev   # «Tiempo dev» (017); el paquete del benchmark sigue siendo com.trastealabs.tiempo.benchmark
TESTPKG=com.trastealabs.tiempo.benchmark
OUT=build/bench
LOG=tools/medidas.log
MEDIA=/sdcard/Android/media/$TESTPKG
EXTRA=""
HOW=""

die() { echo "bench.sh: $1" >&2; exit 1; }

case "$WHAT" in
  arranque) CLASS=StartupBenchmark ;;
  desplazar) CLASS=ScrollBenchmark ;;
  perfil) CLASS=BaselineProfileGenerator ;;
  *) die "uso: sh tools/bench.sh arranque|desplazar|perfil [etiqueta] [ESCENA] [app] [sinperfil]" ;;
esac
case "$TAG" in app|sinperfil|*_*|RAIN|STORM|SNOW|FOG|CLOUDS) die "falta la etiqueta: sh tools/bench.sh $WHAT <etiqueta> $TAG" ;; esac
[ $# -gt 0 ] && shift
[ $# -gt 0 ] && shift
for opt in "$@"; do
  case "$opt" in
    app) [ "$WHAT" = "arranque" ] || die "«app» solo vale con arranque"; EXTRA="$EXTRA -e target app" ;;
    sinperfil) EXTRA="$EXTRA -e compile none" ;;
    *[!A-Z_]*) die "no entiendo «$opt» (ESCENA en mayúsculas, app o sinperfil)" ;;
    *) EXTRA="$EXTRA -e scene $opt" ;;
  esac
  HOW="$HOW $opt"
done

DEVICES=$(adb devices | tr -d '\r' | awk 'NR>1 && $2=="device" {print $1}')
WIRELESS=$(adb devices | tr -d '\r' | awk 'NR>1 && NF>=2 && ($1 ~ /:[0-9]+$/ || $1 ~ /_adb-tls/) {print $1}')
EMULATORS=$(echo "$DEVICES" | awk '/^emulator-/')
PHONES=$(echo "$DEVICES" | awk '!/^emulator-/ && !/:[0-9]+$/ && !/_adb-tls/')

if [ "$WHAT" = "perfil" ] || [ "$BENCH_TARGET" = "emulator" ]; then
  # Con el emulador de otro proyecto abierto a la vez, el tuyo se dice con ANDROID_SERIAL=emulator-5560 (031).
  # Si se dice y no está, se para: seguir con el que haya sería instalar en el de otro proyecto.
  if [ -n "$ANDROID_SERIAL" ]; then
    echo "$EMULATORS" | grep -qx -- "$ANDROID_SERIAL" || die "ANDROID_SERIAL dice $ANDROID_SERIAL y no es un emulador encendido"
    SERIAL=$ANDROID_SERIAL
  else
    [ "$(echo "$EMULATORS" | grep -c .)" = "1" ] || die "hace falta exactamente un emulador en adb devices, o decir cuál con ANDROID_SERIAL"
    SERIAL=$EMULATORS
  fi
  EMULATOR=1
else
  [ -z "$WIRELESS" ] || die "hay una conexión inalámbrica en adb devices ($WIRELESS): pasa el OPPO a cable USB (adb disconnect) y repite"
  [ "$(echo "$PHONES" | grep -c .)" = "1" ] || die "hace falta exactamente un móvil por cable en adb devices"
  SERIAL=$PHONES
  [ -z "$ANDROID_SERIAL" ] || [ "$ANDROID_SERIAL" = "$SERIAL" ] || die "ANDROID_SERIAL dice $ANDROID_SERIAL y el móvil por cable es $SERIAL"
  EMULATOR=0
fi
export ANDROID_SERIAL="$SERIAL"
echo "Dispositivo: $SERIAL"

HZ=$(adb shell dumpsys display | grep -oE "renderFrameRate [0-9.]+" | head -1 | tr -d '\r')
MODE=$(adb shell dumpsys display | grep -oE "mDisplayModeSpecs=\{baseModeId=[0-9]+ [^}]*" | head -1 | tr -d '\r')
echo "Hz: ${HZ:-?} | $MODE"

# Las variantes las crea el plugin de perfiles a partir de `perf` (misma app y clave de debug que `medir.sh`, con la demo):
# nonMinifiedPerf para generar el perfil, benchmarkPerf (R8 + perfil) para medir. Nada de connectedAndroidTest.
# Se compila y se instala aparte, solo en $SERIAL: las tareas `install…` de Gradle instalan en todo lo que haya conectado.
if [ "$WHAT" = "perfil" ]; then VARIANT=NonMinifiedPerf; FOLDER=nonMinifiedPerf; else VARIANT=BenchmarkPerf; FOLDER=benchmarkPerf; fi
./gradlew ":app:assemble$VARIANT" ":benchmark:assemble$VARIANT" --console=plain -q || die "no se pudo compilar"
for module in app benchmark; do
  adb install -r -t "$(ls -t $module/build/outputs/apk/$FOLDER/*.apk | head -1)" >/dev/null || die "no se pudo instalar $module"
done
adb shell input keyevent 224    # despierta la pantalla

ARGS="-e class $TESTPKG.$CLASS$EXTRA"
# En el emulador el Macrobenchmark se niega a medir; se le deja (los números allí no valen, solo se prueba el script).
[ "$EMULATOR" = 1 ] && ARGS="$ARGS -e androidx.benchmark.suppressErrors EMULATOR,LOW-BATTERY,NOT-PROFILEABLE"
# ColorOS retiene el proceso tras `am kill` y el Macrobenchmark exige que no esté en marcha: repetir tras Inicio hasta que `pidof` no dé nada.
if [ "$WHAT" = "arranque" ]; then
  for try in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15; do
    adb shell am force-stop "$PKG"
    [ -z "$(adb shell pidof $PKG)" ] && break
    adb shell input keyevent 3
    sleep 1
  done
fi
adb shell "rm -f $MEDIA/*.json $MEDIA/*.perfetto-trace $MEDIA/*-prof*.txt" >/dev/null 2>&1

adb shell am instrument -w $ARGS $TESTPKG/androidx.test.runner.AndroidJUnitRunner | tee "$OUT.instrument.txt" | tail -25
grep -q "^OK (" "$OUT.instrument.txt" || die "el instrumentado no acabó bien (mira $OUT.instrument.txt)"

if [ "$WHAT" = "perfil" ]; then
  rm -rf "$OUT"; mkdir -p "$OUT"
  adb pull "$MEDIA/." "$OUT/" >/dev/null || die "no hay resultados en $MEDIA"
  # 031 (REN-01): el generador deja un perfil por recorrido, y antes solo se cogía el primero. Se juntan todos, sin las reglas de
  # la demo (no existe en la app publicada), ordenados y sin repetir, para que los ficheros del repo cambien lo mínimo.
  ls "$OUT"/*baseline-prof*.txt >/dev/null 2>&1 || die "el generador no dejó ningún baseline-prof.txt en $OUT"
  ls "$OUT"/*startup-prof*.txt >/dev/null 2>&1 || die "el generador no dejó ningún startup-prof.txt en $OUT"
  # Se preparan aparte y solo se copian al repo si están enteros.
  DEST=app/src/main/generated/baselineProfiles
  READY=$OUT/listo
  mkdir -p "$DEST" "$READY"
  cat "$OUT"/*baseline-prof*.txt "$OUT"/*startup-prof*.txt | tr -d '\r' | grep -v "com/trastealabs/tiempo/demo/" | sort -u > "$READY/baseline-prof.txt"
  cat "$OUT"/*startup-prof*.txt | tr -d '\r' | grep -v "com/trastealabs/tiempo/demo/" | sort -u > "$READY/startup-prof.txt"
  for f in baseline-prof startup-prof; do
    grep -q "com/trastealabs/tiempo/ui/MainActivity;" "$READY/$f.txt" || die "$f.txt no lleva MainActivity: el recorrido no abrió la app"
    echo "$f: $(grep -c . "$READY/$f.txt") reglas ($(grep -c 'com/trastealabs/tiempo' "$READY/$f.txt") de la app)"
  done
  cp "$READY/baseline-prof.txt" "$READY/startup-prof.txt" "$DEST/"
  exit 0
fi

rm -rf "$OUT"; mkdir -p "$OUT"
mv "$OUT.instrument.txt" "$OUT/instrument.txt"
adb pull "$MEDIA/." "$OUT/" >/dev/null || die "no hay resultados en $MEDIA"
JSON=$(ls "$OUT"/*.json | head -1)
LINE=$($PY -I - "$JSON" "$WHAT" <<'EOF'
import json, sys
d = json.load(open(sys.argv[1], encoding="utf-8"))
b = d["benchmarks"][0]
m, s = b["metrics"], b.get("sampledMetrics", {})
if sys.argv[2] == "arranque":
    t = m["timeToInitialDisplayMs"]
    runs = ",".join("%d" % r for r in t["runs"])
    print("timeToInitialDisplayMs mediana %.1f ms | min %.1f | max %.1f | %d iteraciones | %s" % (t["median"], t["minimum"], t["maximum"], len(t["runs"]), runs), end="")
    f = m.get("timeToFullDisplayMs")   # solo con `app` (031): MainActivity dice cuándo se ve el tiempo
    if f:
        print(" | timeToFullDisplayMs mediana %.1f ms | min %.1f | max %.1f" % (f["median"], f["minimum"], f["maximum"]))
else:
    o = s["frameOverrunMs"]
    print("frameOverrunMs P50 %.1f | P90 %.1f | P95 %.1f | P99 %.1f | duracion P50 %.1f P90 %.1f" % (o["P50"], o["P90"], o["P95"], o["P99"], s["frameDurationCpuMs"]["P50"], s["frameDurationCpuMs"]["P90"]))
EOF
)
line="$(date '+%Y-%m-%d %H:%M') | $TAG | bench $WHAT$HOW | $SERIAL | ${HZ:-?} | $LINE"
echo "$line"
echo "$line" >> "$LOG"
