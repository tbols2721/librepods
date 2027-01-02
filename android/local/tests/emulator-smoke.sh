#!/usr/bin/env bash
set -euo pipefail
apk=$1
code=$2
[[ "$code" =~ ^[1-9][0-9]*$ ]]
mapfile -t devices < <(adb devices | awk 'NR>1 && $2=="device"{print $1}')
[[ ${#devices[@]} -eq 1 && ${devices[0]} == emulator-* ]]
package=io.github.tbols2721.budslocal
adb install -r "$apk" >/dev/null
adb shell pm revoke "$package" android.permission.BLUETOOTH_CONNECT >/dev/null 2>&1 || true
echo "Stage: initial permission-denied launch"
adb shell am force-stop "$package"
adb shell am start -W -n "$package/.MainActivity"
fixture=$(mktemp -d); trap 'rm -rf "$fixture"' EXIT
function snapshot(){
 adb shell uiautomator dump /sdcard/buds-test-ui.xml >/dev/null
 adb pull /sdcard/buds-test-ui.xml "$fixture/ui.xml" >/dev/null 2>&1
}
function wait_text(){
 for _ in $(seq 1 12); do snapshot; if grep -Fq "$1" "$fixture/ui.xml"; then return 0; fi; sleep 1; done
 echo "Expected visible emulator UI missing: $1"
 # Report the actual foreground component on this isolated synthetic emulator.
 adb shell dumpsys activity activities | grep -m1 'mResumedActivity' || true
 return 1
}
function tap_text(){
 snapshot
 local point
 point=$(python3 - "$fixture/ui.xml" "$1" <<'PY'
import re,sys,xml.etree.ElementTree as E
for node in E.parse(sys.argv[1]).iter('node'):
 if node.attrib.get('text')==sys.argv[2] and node.attrib.get('enabled')=='true':
  coords=list(map(int,re.findall(r'\d+',node.attrib['bounds'])))
  assert len(coords)==4 and coords[0]<coords[2] and coords[1]<coords[3]
  print((coords[0]+coords[2])//2,(coords[1]+coords[3])//2);break
else: raise SystemExit('enabled target not found')
PY
 )
 adb shell input tap $point
}
echo "Stage: denied-permission UI"
wait_text 'Buds Local'; wait_text 'Nearby devices permission is required.'; wait_text 'Allow nearby devices'
echo "Stage: offline release history before permission"
tap_text "What's new"
wait_text "Installed version 1.0.$code (build $code)"
wait_text 'Current source changes'
wait_text 'Earlier published Android releases'
wait_text 'Version 1.0.1009 (build 1009)'
wait_text 'Proprietary AirPods controls are not included.'
snapshot
if grep -Fq 'text="CLOSE"' "$fixture/ui.xml"; then tap_text 'CLOSE'; else tap_text 'Close'; fi
wait_text 'Nearby devices permission is required.'
echo "Stage: permission dialog denial"
tap_text 'Allow nearby devices'
# Permission dialog is exercised through the actual OS. Reject first; the
# ordinary app must remain usable and not read paired devices.
sleep 1
snapshot
if grep -Fq 'Don&apos;t allow' "$fixture/ui.xml"; then tap_text "Don't allow"; elif grep -Fq "Don't allow" "$fixture/ui.xml"; then tap_text "Don't allow"; else adb shell input keyevent 4; fi
wait_text 'Nearby devices permission is required.'
# Only the isolated emulator receives this controlled test grant; no external
# or physical device can be addressed by this harness.
echo "Stage: controlled permission grant and relaunch"
adb shell pm grant "$package" android.permission.BLUETOOTH_CONNECT
adb shell am force-stop "$package"
adb shell am start -W -n "$package/.MainActivity" >/dev/null
wait_text 'Buds Local'; wait_text 'No available device selected'; wait_text 'Open Bluetooth settings'
echo "Stage: system Bluetooth settings and Back"
tap_text 'Open Bluetooth settings'; sleep 2
adb shell input keyevent 4; wait_text 'Buds Local'
# Exercise pause/resume across the launcher without a physical Bluetooth device.
echo "Stage: Home pause/resume"
adb shell input keyevent KEYCODE_HOME; sleep 1
adb shell am start -W -n "$package/.MainActivity" >/dev/null; wait_text 'No available device selected'
echo "Stage: force-stop/relaunch"
adb shell am force-stop "$package"; adb shell am start -W -n "$package/.MainActivity"; wait_text 'No available device selected'
# Inspect the package only for its own forbidden permissions, not any other app.
if adb shell dumpsys package "$package" | grep -Eq 'android.permission.(INTERNET|BLUETOOTH_PRIVILEGED|ACCESS_FINE_LOCATION|BLUETOOTH_SCAN|SYSTEM_ALERT_WINDOW)'; then echo 'Unexpected permission in local companion package'; exit 1; fi
adb shell rm -f /sdcard/buds-test-ui.xml
printf 'Actual signed release bytes installed; denied/granted permission, no paired device, system settings and relaunch passed. No physical AirPods test.\n'
