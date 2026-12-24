#!/usr/bin/env bash
# Copies Shizuku's automation token into Saturation50 through Shizuku's own screen.
# The token stays on the phone: it is neither printed nor written to this computer.
set -euo pipefail

adb shell <<'PHONE'
X=/data/local/tmp/sat50_ui.xml
trap 'rm -f $X' EXIT
dump() { rm -f $X; uiautomator dump $X >/dev/null 2>&1; }

monkey -p moe.shizuku.privileged.api -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 2
n=0
while [ $n -lt 5 ]; do
  dump
  B=$(tr '>' '\n' < $X | grep -E 'text="(의도 보기|View intents)"' | sed -n 's/.*bounds="\[\([0-9]*\),\([0-9]*\)\]\[\([0-9]*\),\([0-9]*\)\]".*/\1 \2 \3 \4/p')
  [ -n "$B" ] && break
  input swipe 540 1800 540 800 300; sleep 1
  n=$((n+1))
done
if [ -z "$B" ]; then echo "Shizuku's intent screen was not found (unlock the phone and retry)"; exit 1; fi
set -- $B
input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep 2
dump
TOKEN=$(tr '>' '\n' < $X | grep EditText | sed -n 's/.* text="\([^"]*\)".*/\1/p' | grep -vE '[. ]' | tail -1)
rm -f $X
input keyevent BACK; input keyevent HOME
if [ ${#TOKEN} -lt 16 ]; then echo "Shizuku token was not found"; exit 1; fi
if am broadcast -n com.custom.saturation50/.TokenReceiver --es token "$TOKEN" | grep -q 'result=1'; then
  echo "Shizuku token stored in Saturation50"
else
  echo "Saturation50 did not accept the token"; exit 1
fi
PHONE
