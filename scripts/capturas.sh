#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-or-later
# Genera las capturas de la ficha de F-Droid en un emulador, en español y en inglés, y las deja
# en fastlane/metadata/android/{es-ES,en-US}/images/phoneScreenshots/.
# Requiere el SDK de Android y un emulador ya arrancado (API 33 o posterior). No usa Docker.
# En Windows se ejecuta con Git Bash. Nunca instala nada en un móvil conectado.
# Uso: scripts/capturas.sh
set -euo pipefail

raiz="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
paquete=es.jesuspavonabian.tuguiador
temporal="$(mktemp -d)"

sdk="${ANDROID_HOME:-${LOCALAPPDATA:+$LOCALAPPDATA/Android/Sdk}}"
sdk="${sdk:-$HOME/Android/Sdk}"
if command -v cygpath > /dev/null; then
    export ANDROID_HOME="$(cygpath -m "$sdk")"
    sdk="$(cygpath -u "$sdk")"
    export JAVA_HOME="${JAVA_HOME:-C:/Program Files/Android/Android Studio/jbr}"
else
    export ANDROID_HOME="$sdk"
fi
adb="$sdk/platform-tools/adb"
command -v "$adb" > /dev/null || { echo "No encuentro adb en $adb. Define ANDROID_HOME." >&2; exit 1; }

emulador="$("$adb" devices | tr -d '\r' | awk '$1 ~ /^emulator-/ && $2 == "device" { print $1; exit }')"
[ -n "$emulador" ] || { echo "No hay ningún emulador arrancado. Arráncalo y vuelve a lanzar el script." >&2; exit 1; }
# Gradle y adb quedan limitados a ese emulador.
export ANDROID_SERIAL="$emulador"
# Evita que Git Bash reescriba las rutas que van al dispositivo.
adb_() { MSYS_NO_PATHCONV=1 "$adb" -s "$emulador" "$@"; }

api="$(adb_ shell getprop ro.build.version.sdk | tr -d '\r')"
[ "$api" -ge 33 ] || { echo "El emulador es API $api; hace falta la 33 o posterior para cambiar el idioma." >&2; exit 1; }

modo_noche="$(adb_ shell cmd uimode night | tr -d '\r' | awk '{ print $NF }')"
avisos="$(adb_ shell settings get global heads_up_notifications_enabled | tr -d '\r')"
restaurar() {
    if [ "$avisos" = null ]; then
        adb_ shell settings delete global heads_up_notifications_enabled > /dev/null 2>&1 || true
    else
        adb_ shell settings put global heads_up_notifications_enabled "$avisos" > /dev/null 2>&1 || true
    fi
    adb_ shell am broadcast -a com.android.systemui.demo -e command exit > /dev/null 2>&1 || true
    adb_ shell cmd statusbar send-disable-flag none > /dev/null 2>&1 || true
    adb_ shell cmd locale set-app-locales "$paquete" --locales "" > /dev/null 2>&1 || true
    adb_ shell cmd uimode night "$modo_noche" > /dev/null 2>&1 || true
    adb_ shell run-as "$paquete" rm -rf files/capturas > /dev/null 2>&1 || true
    rm -rf "$temporal"
}
trap restaurar EXIT

echo "== Compilar e instalar en $emulador =="
(cd "$raiz" && bash ./gradlew --console=plain -q installDebug installDebugAndroidTest)

# Tema claro y barra de estado fija: misma hora, batería llena y sin notificaciones, tampoco
# las emergentes.
adb_ shell cmd uimode night no > /dev/null
adb_ shell settings put global sysui_demo_allowed 1
adb_ shell settings put global heads_up_notifications_enabled 0
demo() { adb_ shell am broadcast -a com.android.systemui.demo -e command "$@" > /dev/null; }
demo enter
demo clock -e hhmm 1200
demo battery -e level 100 -e plugged false
demo network -e wifi show -e level 4 -e fully true -e mobile hide
demo notifications -e visible false
adb_ shell cmd statusbar send-disable-flag notification-icons

for idioma in es-ES en-US; do
    echo "== Capturas en $idioma =="
    adb_ shell run-as "$paquete" rm -rf files/capturas
    adb_ shell cmd locale set-app-locales "$paquete" --locales "$idioma"
    resultado="$(adb_ shell am instrument -w -e class "$paquete.CapturasTest" -e capturas true \
        "$paquete.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r')"
    # am instrument no devuelve error si falla un test: hay que leer el resumen.
    grep -q "^OK (5 tests)" <<< "$resultado" || { echo "$resultado" >&2; echo "Han fallado las capturas." >&2; exit 1; }
    mkdir -p "$temporal/$idioma"
    for nombre in 1_lista 2_detalle 2_paso_a_paso 3_nuevo 4_vacia; do
        adb_ exec-out run-as "$paquete" cat "files/capturas/$nombre.png" > "$temporal/$idioma/$nombre.png"
        [ -s "$temporal/$idioma/$nombre.png" ] || { echo "La captura $nombre está vacía." >&2; exit 1; }
    done
done

# Solo se sustituyen las capturas anteriores cuando todas las nuevas han salido bien.
for idioma in es-ES en-US; do
    destino="$raiz/fastlane/metadata/android/$idioma/images/phoneScreenshots"
    mkdir -p "$destino"
    cp "$temporal/$idioma"/*.png "$destino/"
    echo "Capturas en $destino"
done
