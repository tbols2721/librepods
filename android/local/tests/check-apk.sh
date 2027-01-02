#!/usr/bin/env bash
set -euo pipefail
apk=$1
code=$2
[[ "$code" =~ ^[0-9]+$ ]]
: "${ANDROID_HOME:?}"
aapt="$ANDROID_HOME/build-tools/36.0.0/aapt"
badging=$("$aapt" dump badging "$apk")
grep -Fq "package: name='io.github.tbols2721.budslocal' versionCode='$code' versionName='1.0.$code'" <<< "$badging"
permissions=$("$aapt" dump permissions "$apk" | sed -n "s/^uses-permission: name='\([^']*\)'.*/\1/p" | sort -u)
test "$permissions" = $'android.permission.BLUETOOTH_CONNECT\nandroid.permission.MODIFY_AUDIO_SETTINGS'
python3 - "$apk" "$(dirname "$0")/../release/history.json" <<'PY'
import json,sys,zipfile
with zipfile.ZipFile(sys.argv[1]) as z:
 names=z.namelist(); assert len(names)==len(set(names)); assert 'AndroidManifest.xml' in names
 assert 'assets/COPYING' in names and 'assets/NOTICE.txt' in names
 assert b'GNU GENERAL PUBLIC LICENSE' in z.read('assets/COPYING')
 assert not any(x.startswith('lib/') or 'xposed' in x.lower() or 'res-apple' in x or 'sf_pro' in x or x.endswith(('.mp4','.otf','.ttf','.wav')) for x in names), 'Unexpected native/Apple media asset'
 dex_all=b'\0'.join(z.read(name) for name in names if name.startswith('classes') and name.endswith('.dex'))
 history=json.load(open(sys.argv[2], encoding='utf-8'))
 current='\n'.join('- '+line for line in history['current'])
 released='\n\n'.join('Version 1.0.'+str(row['build'])+' (build '+str(row['build'])+')\n'+'\n'.join('- '+line for line in row['changes']) for row in history['released'])
 for section in (current,released,history['limit']):
  assert section.encode('ascii') in dex_all, 'Contiguous canonical release history section missing from APK'
 for name in names:
  if name.startswith('classes') and name.endswith('.dex'):
   dex=z.read(name)
   assert b'me/kavishdevar/librepods' not in dex
   assert b'setHiddenApiExemptions' not in dex and b'XposedService' not in dex
print('APK manifest identity, exact permissions, and runtime payload boundary passed')
PY
