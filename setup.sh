#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

# Rebuild when the APK is missing or older than any source
if [ ! -f out/Saturation50.apk ] || [ -n "$(find src AndroidManifest.xml -newer out/Saturation50.apk)" ]; then
  ./build.sh
fi

echo "=== 1. Configure Shizuku permissions (if installed) ==="
if adb shell pm list packages | grep -q "moe.shizuku.privileged.api"; then
  adb shell pm grant moe.shizuku.privileged.api android.permission.WRITE_SECURE_SETTINGS
  adb shell pm grant moe.shizuku.privileged.api android.permission.POST_NOTIFICATIONS
  adb shell dumpsys deviceidle whitelist +moe.shizuku.privileged.api
fi

echo "=== 2. Mute camera & screenshot audio in ALL ringer modes (persistent) ==="
adb shell appops set com.motorola.camera3 PLAY_AUDIO ignore
adb shell appops set com.android.systemui PLAY_AUDIO ignore

echo "=== 3. Disable ADB authorization timeout & floating rotation button ==="
adb shell settings put global adb_allowed_connection_time 0
adb shell settings put secure show_rotation_suggestions 0

# Whenever the next alarm changes, Digital Wellbeing resets saturation to 100. Survives reboots.
echo "=== 4. Disable Digital Wellbeing (it undoes the 50% saturation) ==="
if adb shell pm list packages | grep -q "com.google.android.apps.wellbeing"; then
  adb shell pm disable-user --user 0 com.google.android.apps.wellbeing
fi

# Last: an update re-applies at once and turns wireless debugging off, which would cut this script
# off when running over wireless adb. Grants survive updates, so they are only needed the first time.
echo "=== 5. Install Saturation50 ==="
if adb shell pm list packages | grep -q "com.custom.saturation50"; then
  adb install -r out/Saturation50.apk
else
  adb install out/Saturation50.apk
  adb shell pm grant com.custom.saturation50 android.permission.WRITE_SECURE_SETTINGS
  adb shell dumpsys deviceidle whitelist +com.custom.saturation50
fi

echo "=== 6. Let Saturation50 start Shizuku directly ==="
./link_shizuku.sh || echo "Skipped: without the token it still works, but waits for Shizuku's own boot start."

echo "Done! In thedjchi/Shizuku: pair once, enable Start on boot, and turn TCP mode OFF"
echo "(TCP mode is on by default and keeps an adb port open even with wireless debugging off)."
echo "Allow Saturation50 in Shizuku, then reboot on Wi-Fi to apply."
