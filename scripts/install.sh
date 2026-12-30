#!/usr/bin/env bash
# Build TailGunner and install it on a connected Android phone with adb.
# Usage: scripts/install.sh [--release] [--skip-build] [--check] [--serial SERIAL]
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
RELEASE=0
SKIP_BUILD=0
CHECK_ONLY=0
SERIAL=""

usage() {
  sed -n '2,3p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
}

while [ $# -gt 0 ]; do
  case "$1" in
    --release) RELEASE=1 ;;
    --skip-build) SKIP_BUILD=1 ;;
    --check) CHECK_ONLY=1 ;;
    --serial) shift; SERIAL="${1:-}" ;;
    -h|--help) usage; exit 0 ;;
    *) echo "Unknown option: $1" >&2; usage >&2; exit 2 ;;
  esac
  shift
done

fail() { echo "TailGunner installer: $1" >&2; exit 1; }

VARIANT=$([ "$RELEASE" -eq 1 ] && echo release || echo debug)
APK="$ROOT/app/build/outputs/apk/$VARIANT/app-$VARIANT.apk"
APP_ID="com.tailgunner450.app"

find_adb() {
  local sdk
  for sdk in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "$HOME/Android/Sdk" "$HOME/Library/Android/sdk"; do
    [ -n "$sdk" ] || continue
    if [ -x "$sdk/platform-tools/adb" ]; then echo "$sdk/platform-tools/adb"; return 0; fi
  done
  command -v adb 2>/dev/null || true
}

ADB="$(find_adb)"
JAVA_HOME_FOUND=""
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVA_HOME_FOUND="$JAVA_HOME"
elif command -v java >/dev/null 2>&1; then
  JAVA_BIN="$(command -v java)"
  JAVA_HOME_FOUND="$(dirname "$(dirname "$(readlink -f "$JAVA_BIN" 2>/dev/null || echo "$JAVA_BIN")")")"
fi

echo "TailGunner installer ($VARIANT)"
echo "  repository : $ROOT"
echo "  adb        : ${ADB:-NOT FOUND}"
echo "  JAVA_HOME  : ${JAVA_HOME_FOUND:-NOT FOUND}"

adb_cmd() {
  if [ -n "$SERIAL" ]; then "$ADB" -s "$SERIAL" "$@"; else "$ADB" "$@"; fi
}

if [ "$CHECK_ONLY" -eq 1 ]; then
  [ -n "$ADB" ] || fail "adb not found. Install Android SDK Platform-Tools and set ANDROID_HOME."
  DEVICES="$("$ADB" devices | awk 'NR>1 && $2 == "device" { print $1 }' | paste -sd ', ' - 2>/dev/null || true)"
  echo "  devices    : ${DEVICES:-none authorised yet (connect a phone with USB debugging on)}"
  echo "Check only: nothing was built or installed."
  exit 0
fi

[ -n "$ADB" ] || fail "adb not found. Install Android SDK Platform-Tools, or set ANDROID_HOME / ANDROID_SDK_ROOT (see docs/SETUP.md)."

if [ "$SKIP_BUILD" -eq 0 ]; then
  [ -n "$JAVA_HOME_FOUND" ] || fail "No working JDK found. Install JDK 17+ (JDK 21 tested) and set JAVA_HOME, then run this again."
  export JAVA_HOME="$JAVA_HOME_FOUND"
  [ -x "$ROOT/gradlew" ] || fail "Gradle wrapper missing at $ROOT/gradlew"
  TASK=$([ "$RELEASE" -eq 1 ] && echo ':app:assembleRelease' || echo ':app:assembleDebug')
  echo "Building $TASK (first run downloads Gradle and dependencies)..."
  (cd "$ROOT" && ./gradlew "$TASK" --console=plain) || fail "Gradle build failed."
fi

[ -f "$APK" ] || fail "APK not found at $APK. Run without --skip-build first."

COUNT="$("$ADB" devices | awk 'NR>1 && $2 == "device" { n++ } END { print n+0 }')"
if [ -z "$SERIAL" ] && [ "$COUNT" -gt 1 ]; then
  SERIALS="$("$ADB" devices | awk 'NR>1 && $2 == "device" { printf "%s ", $1 }')"
  fail "More than one phone is connected ($SERIALS). Re-run with --serial <serial>."
fi
[ "$COUNT" -gt 0 ] || fail "No authorised Android phone found. Unlock it, enable USB debugging, accept the RSA prompt and retry."

echo "Installing $APK ..."
adb_cmd install -r "$APK"

if [ "$RELEASE" -eq 1 ]; then
  echo "Installed the release build. It is unminified and debug-signed for personal sideloading only."
fi
echo "Done. Open TailGunner on the phone, then follow docs/SETUP.md for Shizuku and first-run steps."
echo "  package: $APP_ID"
