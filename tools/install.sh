#!/bin/sh
# Installs or updates the launcher and compiles it fully; without that, scrolling stutters.
# Usage: tools/install.sh <TV address>:<port> [file.apk]     (default: the APK built from this source)
# The Home helper starts the app again before compiling ends, so an enabled helper is switched off and on once to
# make the app restart with the compiled code. Never use "am force-stop" on the launcher.
# With another applicationId, run it as: APP=your.id tools/install.sh ...
set -e
TV=${1:?Usage: tools/install.sh <TV address>:<port> [file.apk]}
APK=${2:-$(dirname "$0")/../app/build/outputs/apk/release/app-release.apk}
APP=${APP:-dev.prota.launcher}
SERVICE=$APP/dev.prota.launcher.HomeService
[ -f "$APK" ] || { echo "No APK at $APK"; exit 1; }
tv() { adb -s "$TV" shell "$1" </dev/null | tr -d '\r'; }
adb -s "$TV" install -r "$APK"
tv "cmd package compile -m speed -f $APP"
HELPERS=$(tv "settings get secure enabled_accessibility_services")
[ "$HELPERS" = "$SERVICE" ] || { echo "Installed. The list of accessibility services is '$HELPERS' and was left alone. First install: continue with step 3 in docs/INSTALL.md. Otherwise restart the TV once."; exit 0; }
restore() { tv "settings put secure enabled_accessibility_services $HELPERS; settings put secure accessibility_enabled 1"; }
trap restore EXIT
tv "settings delete secure enabled_accessibility_services; am start -a android.settings.SETTINGS; sleep 2; am kill $APP; sleep 1; pidof $APP" || true
restore; trap - EXIT; sleep 2
tv "input keyevent 3; dumpsys accessibility | grep 'Bound services' | cut -c1-70"
