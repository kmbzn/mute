#!/usr/bin/env bash
set -euo pipefail

echo "=== Restoring stock audio, saturation, and rotation settings ==="
adb shell appops set com.motorola.camera3 PLAY_AUDIO allow
adb shell appops set com.android.systemui PLAY_AUDIO allow
adb shell cmd color_display set-saturation 100
adb shell settings put secure show_rotation_suggestions 1
adb shell pm enable com.google.android.apps.wellbeing || true

echo "=== Uninstalling Saturation50 (and optionally Shizuku) ==="
adb uninstall com.custom.saturation50 || true
echo "Reboot to restore AudioSystem FOR_SYSTEM=11 default. To also remove Shizuku: adb uninstall moe.shizuku.privileged.api"
