# Buds Local fork instructions

- Preserve upstream LibrePods GPL-3.0-or-later notices and history. The shipped
  app is `android/local` only; do not build/publish the legacy upstream app,
  restricted Apple media/font, root modules or upstream branding.
- Only public Android APIs and explicit user-authorized paired-device operations.
  Do not add hidden API exemptions, private reflection, vendor identity spoofing,
  root/Xposed, broad radio scans, device surveillance or permission bypasses.
- No network permission, telemetry or user identifier export. Keep selected-device
  address local and explicit; no background collection. Hardware-dependent feature
  claims need a consenting physical-device test; emulator evidence is scoped.
- Run the hosted `Rootless APK checks` for changes; never bypass the exact source
  and signature gate. See `android/local/PIPELINE.md`. Do not access or expose
  signing secrets, use an unrelated key or overwrite immutable releases.
