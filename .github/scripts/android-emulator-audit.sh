#!/usr/bin/env bash
set -Eeuo pipefail

PACKAGE="com.aistudio.nadielfan.vqmtkx"
OUT="emulator-audit"
mkdir -p "$OUT"

adb wait-for-device
adb shell getprop ro.build.version.release > "$OUT/android-version.txt"
adb shell getprop ro.product.model > "$OUT/device-model.txt"
adb shell wm size > "$OUT/display-size.txt"
adb shell wm density > "$OUT/display-density.txt"

echo "Installing debug APK..."
adb install -r app/build/outputs/apk/debug/app-debug.apk | tee "$OUT/install.txt"

adb logcat -c
echo "Launching $PACKAGE..."
adb shell monkey -p "$PACKAGE" -c android.intent.category.LAUNCHER 1 2>&1 | tee "$OUT/launch.txt"

# Capture both the immediate screen and a settled screen after startup work.
sleep 8
adb exec-out screencap -p > "$OUT/screen-startup.png"
sleep 12
adb exec-out screencap -p > "$OUT/screen-settled.png"

# Save the visible accessibility/UI hierarchy for text, bounds and control inspection.
adb shell uiautomator dump /sdcard/window.xml >/dev/null 2>&1 || true
adb pull /sdcard/window.xml "$OUT/window-hierarchy.xml" >/dev/null 2>&1 || true

# Capture app process, activity state and the complete logcat for diagnosis.
adb shell dumpsys activity activities > "$OUT/activity-state.txt"
adb shell pidof "$PACKAGE" > "$OUT/app-pid.txt" || true
adb logcat -d -v threadtime > "$OUT/logcat-full.txt"

# Create a concise error extract while retaining the full log.
grep -Ein "FATAL EXCEPTION|Fatal signal|ANR in|AndroidRuntime|SecurityException|PERMISSION_DENIED" "$OUT/logcat-full.txt" > "$OUT/logcat-errors.txt" || true

{
  echo "NADI EL FAN - ANDROID EMULATOR AUDIT"
  echo "Package: $PACKAGE"
  echo "Commit: ${GITHUB_SHA:-unknown}"
  echo "Run: ${GITHUB_SERVER_URL:-https://github.com}/${GITHUB_REPOSITORY:-unknown}/actions/runs/${GITHUB_RUN_ID:-unknown}"
  echo
  echo "Files:"
  find "$OUT" -maxdepth 1 -type f -printf '%f (%s bytes)\n' | sort
  echo
  echo "Crash / ANR / permission-related log matches:"
  if [[ -s "$OUT/logcat-errors.txt" ]]; then cat "$OUT/logcat-errors.txt"; else echo "No matching lines found."; fi
} > "$OUT/REPORT.txt"

# Fail the job on a detected fatal crash or ANR, but keep artifacts via the
# workflow's always() upload step.
if grep -Eiq "FATAL EXCEPTION|Fatal signal|ANR in" "$OUT/logcat-full.txt"; then
  echo "A fatal crash or ANR was detected. See emulator-audit/logcat-errors.txt."
  exit 1
fi

if ! grep -q "$PACKAGE" "$OUT/app-pid.txt" 2>/dev/null; then
  echo "The app process was not found after launch."
  exit 1
fi

echo "Emulator audit completed. Screenshots and diagnostics are in $OUT/."
