# Priva 1.4.4 maintenance checks

The December 18, 2026 checks used the Infinix HOT 70 (X6895) running Android 16, user 0. All device tests ran against `app.priva.vault.acceptance` with synthetic data. The personal installation and Android provider settings stayed unchanged.

## Compatibility and build

Priva still targets API 36 and supports installation from API 33. Compose UI 1.13.1 requires compilation against SDK 37.1. The Gradle wrapper pins the distribution checksum. The wrapper JAR matched the [published Gradle checksum](https://gradle.org/release-checksums/). The build uses JDK 17, Gradle [9.9.4](https://docs.gradle.org/9.9.4/release-notes.html), Android Gradle plugin [9.5.3](https://developer.android.com/build/releases/agp-9-5-0-release-notes) with built-in Kotlin, and Kotlin and Compose compiler 2.5.0.

The [version catalog](../../gradle/libs.versions.toml) selects Compose BOM 2026.12.00, stable Material 3 1.5.0, Lifecycle 2.11.1, Navigation 2.10.2, Activity 1.13.0, Startup 1.2.0 and ProfileInstaller 1.4.1. Bouncy Castle 1.87 is confined to JVM tests. Production continues to use Argon2Kt. Jackson Core 2.23.1 replaces 2.21.3 for the [field name parsing fix](https://github.com/FasterXML/jackson-core/security/advisories/GHSA-649p-m576-vr99). Encryption, the vault schema and the backup format are unchanged.

## Storage and authentication

- All 33 JVM tests passed, including rejection of plain, escaped and multibyte JSON field names over the 32-character limit. The independent Python reader matched the new writer's fixture and rejected a modified authentication tag.
- Run AcceptanceTest#outbound in a clean 1.4.3 QA install. Update the QA APK and instrumentation package in place and run AcceptanceTest#upgrade without clearing data. The encrypted vault matched before and after installation and first unlock. All six records matched the old backup. Saving a changed order and unlocking again preserved all fields.
- AcceptanceTest#attemptWriteFailures injected failed writes before derivation and after authenticated decryption. Both withheld access and preserved the vault bytes. A subsequent healthy unlock succeeded and cleared the counter.
- RecoveryTest#interruptUnlock deliberately killed the QA process during the fifth attempt. RecoveryTest#recoverUnlock in a fresh process confirmed the saved count, rejection of the correct passphrase during the delay, successful unlock after expiry and an empty counter. Keep the data between these methods.
- The phone suspended background-only instrumentation during an initial retryClock run. The timing assertion passed with the QA activity in the foreground. The test advances only synthetic deadlines. No phone clock or power settings changed.
- The near-limit vault, oversize rejection, delayed reopen, damaged file, stale writer, rollback and failed publication checks passed. Fingerprint setup, cancellation with masked draft restoration and successful fingerprint unlock passed with owner assistance.

## Performance

[50 trials on the HOT 70](hot70.csv) used 1,000 synthetic entries. The 48th sorted observation is the 95th percentile. Measurements include indexing, authenticated writes and sync where applicable. They exclude UI rendering and keyboard latency. These are diagnostic measurements from a debuggable QA build.

| Operation | p95 | Project target |
| --- | ---: | ---: |
| Search | 12.86 ms | <150 ms |
| Save | 168.22 ms | <500 ms |
| Passphrase unlock | 498.13 ms | <2,000 ms |

## Android 16 device checks

37 distinct 1.4.4 checks passed. This count includes the recovery assertion in the second process. It excludes the intentional process termination and 1.4.3 setup. A temporary login client exercised app selection and package signing checks. Browser and Credential Manager checks used synthetic requests. No live website sign-in, provider switching or personal vault access was needed.

| Test class | Passed | Coverage |
| --- | ---: | --- |
| AcceptanceTest | 8 | Upgrade, write failures, retry clock, stale and damaged data, failed publication, size limits, delayed reopen, timings |
| RecoveryTest | 3 | Interrupted unlock recovery, rollback and publication failures |
| DeviceTest | 2 | Native backup format and simulated 960 dp layout with large text |
| FlowTest | 3 | Authorization, broken biometric shortcut and fingerprint setup |
| HomeTest | 2 | Generator copy with an isolated clipboard and large-text unlock messages |
| PasswordTest | 2 | Browser requests, identity verification, permissions and credential privacy |
| WindowPrivacyTest | 17 | Fingerprint cancellation and success, privacy cover, inactivity, concurrent edits, Autofill setup, feedback, motion, dialogs, generator, groups and links |

Android's notification shade took focus during two Smart Groups runs. One lost access to the view hierarchy and the other saw the privacy cover. Each interrupted run stopped before saving the preference used by the following restart check. Both complete runs with uninterrupted focus passed the pair. The background timeout check used a 30-second setting. Bringing the paused QA task forward after expiry allowed the runner to finish and verify the locked screen.

The QA app, its instrumentation package and the login client were removed after testing. The production installation remained at 1.4.3.

## Release verification

Release lint fell from 25 warnings to **0 errors and 1 warning**. OldTargetApi remains visible because the chosen target is Android 16. No lint baseline or new suppressions were added. The first run after the upgrades found that the compile classpath selected Fragment 1.2.5 through Biometric, while AppCompat brought in 1.5.4 at runtime. A dependency constraint now requires at least 1.5.4 for Activity Result support. The QA APK, instrumentation APK and signed release APK each matched their own pre-alignment SHA-256 hash after rebuilding.

The offline release build passed. The signed APK passed [package checks](../check-apk.sh) for version 17, SDK levels, the permission and component allowlists, disabled backup and cleartext traffic, data extraction exclusions, native libraries and 16 KiB alignment. The single APK signer matched [the pinned public certificate](../stable/release.der). The production APK was checked statically. The runtime checks used the separate QA package.

The local archive is `releases/1.4.4/Priva-1.4.4.apk`. Its SHA-256 is `b018ee75857205f3bd701dca0d23c98baa859a1d432def598afcb904b8a4176f`.
