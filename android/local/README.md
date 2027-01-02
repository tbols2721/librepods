# Buds Local – public Android API companion

This independently modified Android build is part of the public fork of
[LibrePods](https://github.com/librepods-org/librepods), original source and
contributor history retained under GPL-3.0-or-later. This is not an official
LibrePods binary and is not affiliated with Apple. AirPods and AirPods Pro are
Apple trademarks, used here solely to describe compatible paired devices.

The selected build is **`android/local` only** (package
`io.github.tbols2721.budslocal`), separate from the upstream `android/app` source.
It deliberately does not use the upstream hidden-API exemption, reflected
classic L2CAP socket construction, system/root hooks, spoofing, privileged
permissions or third-party service integrations. The current fork removed the
explicit Apple imagery/font directory and unverified videos from its working
source tree; upstream history is preserved. The local APK uses original neutral
vector artwork, Android system fonts and no inherited media or native libraries.
The legacy upstream app directory is retained for source review and is **not a
supported build target** on this fork. No Apple assets are packaged or supplied
as downloadable application content.

## What you can test on a Pixel with AirPods Pro 3

1. Pair earbuds using Android's normal Bluetooth settings.
2. Install the fork's signed Buds Local APK. It has a distinct package and will
   not overwrite the official application.
3. Grant Nearby devices when requested, then choose your already-paired device.
   The list uses Android's user-editable name and a short address suffix only to
   distinguish pairs; it does not verify the AirPods model.
4. See A2DP (media audio) and Headset (call audio) profile state. Connect opens
   system Bluetooth settings; select your paired earbuds there and return to
   verify profile state. Android 17 documents a public
   [`BluetoothDevice.connect`](https://developer.android.com/reference/android/bluetooth/BluetoothDevice#connect())
   method requiring a companion association or privileged permission, but the
   stable API 37 SDK was unavailable in the hosted build. This release targets
   the stable API 36 SDK and does not invoke the API 37 method or reflection.
5. Explicitly request a single read of the selected bonded device's standard
   Bluetooth GATT Battery Service. If the device does not expose it, the app
   reports unavailable, with a 12-second bound, never an invented value.
6. Adjust phone media volume on its current route, open sound settings, or copy
   redacted diagnostics. Clear local selection without unpairing the earbuds.

Proprietary AirPods controls (ANC/transparency switching, ear detection, case or
per-bud battery, hearing assistance, head gestures and Find My) are **not**
implemented here. Upstream LibrePods' Android connection uses a private API
workaround; the Android public socket settings require RFCOMM or LE transport
and the documented LE PSM range is 128–255, not the classic AirPods channel.
See [Android public socket settings](https://developer.android.com/reference/android/bluetooth/BluetoothSocketSettings.Builder),
[Android compatibility test explicitly rejecting classic L2CAP socket settings](https://android.googlesource.com/platform/cts/+/refs/heads/main/tests/tests/bluetooth/src/android/bluetooth/cts/BluetoothSocketSettingsTest.java),
and [upstream documentation](https://github.com/librepods-org/librepods).
No nearby advertisement parsing is used: even if a separate app recognizes
Bluetooth advertisements, they are not reliable evidence of a specific owner's
paired device. No model, location or presence is inferred from other devices.

No network permission, scanning, telemetry, background recorder, root, Xposed,
privileged Bluetooth or cloud backups. Only the chosen paired MAC is saved
locally; names and other device addresses are not persisted. Clearing the local
choice leaves Android pairing unchanged.
A redacted user-initiated diagnostics copy excludes identifiers and pairing keys.

## Release history

Select **What's new** at the top of the dashboard, even without Bluetooth permission. The offline dialog shows the actual installed package version, current source changes and known earlier published versions. See [CHANGELOG.md](CHANGELOG.md). The source notes are canonical in `release/history.json`; GitHub notes add that exact checked build number and corresponding source commit. No iPhone build or proprietary AirPods feature is claimed.

## Build and test

For history updates, edit `release/history.json`, then from the repository root run
`python3 android/local/release/history.py --write` and
`python3 android/local/release/history.py --check`.

Use Java 21, the checked Gradle wrapper, SDK platform 36 and build-tools 36.0.0.
From `android`:

```sh
bash gradlew -p local --no-daemon -PbudsVersionCode=1 assembleRelease
```

This produces an unsigned APK. GitHub Actions performs pure-Java policy checks,
validates the exact unsigned APK permissions/content, synthetic-signs those
same bytes and installs them in a disposable Android emulator. The real
AirPods Pro 3 + Pixel 11 hardware connection, standard Battery Service require the owner's physical-device test; the emulator
cannot establish these claims.

The existing upstream GPL license is in `../../LICENSE`. Source changes and
this independent local edition are GPL-3.0-or-later. Upstream notices remain in
the original tracked sources. See the original project's license and trademark
notice. Current release build source is all in this directory, with the shared
Gradle wrapper in `../gradle/wrapper`.
