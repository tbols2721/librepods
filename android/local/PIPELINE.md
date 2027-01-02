# Checked Android release pipeline

The fork's active hosted workflow is `.github/workflows/ci-android.yml`.
The original upstream workflow definitions are retained as inactive text for
provenance. No upstream Play or Discord deployment is run.

Every pull request and main push checks this shipped source scope: `android/local`,
the shared Gradle wrapper and active workflow. Redacted pinned Gitleaks, plain
Java policy tests, exact unsigned APK manifest/payload validation, synthetic
signing and actual install/permission/status/settings checks run on an isolated
Android 35 emulator. The scope is the distributed local application and CI, not
a security certification of every legacy upstream Linux/Android file.

Release signing happens only after the exact main push passes that check.
The sign job does not check out source or execute a PR script. It accepts the
same run's exact unsigned APK and source/version marker and checks its checksum.
The dedicated `budslocal-release` GitHub environment must restrict deployments to
`main`; it holds two encrypted secrets `BUDS_RELEASE_KEYSTORE_B64` and
`BUDS_RELEASE_PASSWORD` and a nonsecret variable `BUDS_CERT_SHA256`. The PKCS12
key alias is `budslocal-release`. Use a unique app signer, never an upstream or
other application's key. Keep an encrypted recovery copy under the owner's
control, with its recovery password separately protected. A lost key breaks
Android in-place updates. Missing secrets or fingerprint mismatch fails closed.
Signing credentials are passed to `apksigner` through separate temporary protected store-password and key-password files
(apksigner consumes each input separately), and cleaned on exit; no key or password is part of source, artifacts or logs.

The unsigned artifact is aligned then signed. The normal API33+ signature
verification and a separate API24–27 cryptographic v2-block verification both
check the pinned certificate SHA-256. This does not change the app's minSdk; the APK, full SHA-256 and source/package/version
metadata are uploaded. A second secret-free job verifies the actual signed
artifact, package/version, exact certificate and checksum, and installs it on an
isolated emulator before publication. This is not a physical-device or
existing-install upgrade test. The separate publication job has contents-write but no
signing credentials. It creates one immutable version tag `android-v1.0.<code>`
on the checked source using atomic exact ref creation, verifies the ref before
and after publication, never overwrites an existing tag or release, and refuses to
publish an older version after a newer release. Code is `1000 + run_number`, so
PR and manually checked runs can create gaps. The canonical offline history keeps the current source changes separate from actual earlier releases rather than predicting a future run number. Before building, the check job validates generated Java and Markdown views against `release/history.json`, tests strict plain-text validation (including Markdown/mention/URL rejection) and generates the exact checked notes using this run code and source SHA. The APK payload check verifies the notes are embedded; both emulator checks exercise the offline dialog and installed version before Bluetooth permission. The publication job reads the same run’s checked-artifact notes, validates their SHA-256, source, build and GPL corresponding-source link, then passes the file to a draft immutable release, pins its numeric release ID, verifies its exact body bytes (including terminal LF), tag, draft state and the three uploaded asset names, sizes and SHA-256 digests before publication, publishes that same release ID, and repeats the exact checks after publication. A mismatched body leaves the draft unpublished for investigation; it does not overwrite a previous release. Signing credentials and sign-job logic are unchanged.

Pending redundant publication jobs
may be superseded by a newer main run. Every eligible main update goes through
the check and signing gates; no release from PRs, arbitrary branches or manual
check runs. Protect the default branch with a required pull request and
`Rootless APK checks`, and protect immutable tag updates/deletions. Source
updates can be made through a normal reviewed PR.

Install the public `BudsLocal.apk` only after matching its SHA-256 and verifying
the signing fingerprint against the release metadata. An update uses the same
package identity and persistent signer; don't uninstall an existing app unless
intentionally removing data. The first installation is separate from the
upstream package. The physical Bluetooth connection is not established by CI.
