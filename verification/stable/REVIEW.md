# Priva 1.0.0 independent cryptographic review request

**Pending independent review.** This is an engineering handoff for a qualified human reviewer. Test results describe specific observations. They confer no audit opinion or distribution approval.

## Target and decision

Review Android package `app.priva.vault`, version 1.0.0 (4), on Android 13 and Android 16. Both vaults and portable backups use format v1. Please identify risks to confidentiality, integrity and recovery, prioritize fixes, and state whether any unresolved issues should prevent first release. Record the reviewed source manifest digest and signed artifact hashes in the response. If a fix changes the target, document the replacement hashes and retest affected areas.

From the extracted project root, verify `SHA256SUMS` with `sha256sum -c SHA256SUMS`. This checks internal consistency only. Compare the archive digest and public certificate fingerprint with the owner through a trusted channel. The package contains synthetic data only. Use an isolated test installation. Do not use real credentials or request a signing key, password or vault.

## Review map

Source paths below are relative to `app/src/main/java/app/priva/vault/`. Start with [the threat model and design notes](../SECURITY.md). Treat the following as questions for independent examination.

| Area | Source | Questions |
|---|---|---|
| Randomness and key hierarchy | Crypto.kt, Platform.kt | Are data and wrapping keys independent? Are salt and nonce generation, GCM invocation bounds, tags, associated data and domain separation appropriate for edits, exports and restores? |
| Derivation and portability | Crypto.kt, Format.kt, Model.kt | Check Argon2id version, memory, passes, lanes, native binding and passphrase byte semantics. Check exact authenticated headers, strict decoding, size limits, Unicode preservation, future versions and authentication before import. |
| Key lifecycle | Session.kt, Platform.kt, Repository.kt | Check lock and cancellation races, destroyed key reuse, passphrase changes, strong biometric key invalidation, fallback, retry state and single-use export approval. Identify copies kept in managed or native memory. |
| Storage and recovery | Repository.kt, Files.kt, Recovery.kt | Examine all commit boundaries, old snapshots, interrupted rotation, staged readback, stale writers, ownership filtering, partial downloads, offline backup guesses and portable recovery. Check how failure is reported after publication but before metadata is saved. |
| Platform boundaries | MainActivity.kt, Components.kt, Editor.kt, Detail.kt, AndroidManifest.xml and res/xml/exclusions.xml | Check background locking, saved state, IME and clipboard behavior, provider trust, backup exclusions, logs and dependency behavior. The manifest and resources live directly in app/src/main. |
| Distribution | gradle/libs.versions.toml, app/build.gradle.kts, verification/check-apk.sh | Review runtime dependencies, embedded native implementations and release configuration. Check the packaged application against source, signature, supported ABIs and page alignment. |

## Reproduction

Use JDK 17, Android SDK 36 with Build Tools 36.0.0 and the Gradle wrapper. The Android SDK location is machine-specific. Set ANDROID_HOME and ANDROID_SDK_ROOT locally. A fresh dependency cache requires network access. Inspect scripts before execution.

```sh
./gradlew -PprivaAcceptance :app:testDebugUnitTest :app:assembleAcceptance :app:assembleAcceptanceAndroidTest
./gradlew :app:packageRelease :app:signReleaseBundle :app:lintRelease
verification/check-apk.sh app/build/outputs/apk/release/app-release-unsigned.apk 4 1.0.0
uv run --with 'cryptography>=44' verification/interop.py app/build/test-vectors/writer.priva.json
```

The commands above build unsigned inputs without accessing the production key. The Android plugin task `signReleaseBundle` leaves the bundle unsigned because the plugin has no release signing configuration. The separate Priva signing tasks are omitted for review.

The bundled release APK and AAB are under `artifacts/`. Use the SDK's `apksigner verify --verbose --print-certs` on the APK and JDK `jarsigner -verify -verbose -certs` on the bundle. Compare both certificates against `verification/stable/release.der`. Compare the unsigned code and configuration separately.

[The portable reader](../interop.py) is a comparison implementation for the included public fixtures only. It accepts trusted vector parameters and is unsuitable for arbitrary input. It exercises Argon2id, AES-GCM and rejection of a modified tag. The JVM suite uses Bouncy Castle. Device tests use the shipped native implementation. Reviewers should form their own conclusions about these tests and add independent vectors.

For process-death tests, use [the recovery driver](../rc1/recovery.sh) with the serial of a disposable, clean API 33 or 36 device. It creates and removes its QA packages, clears only QA state and deliberately terminates test processes. See the prior [recovery results](../rc1/recovery.csv) and [method runs](../rc1/instrumentation.csv) for context. They were collected on RC1. The stable build has separate evidence. No test requires changing a personal device's fingerprint enrollment.

## Requested response

- Name the reviewer, date, independence or conflicts, exact source and binaries examined, Android versions, scope, methods and limitations.
- For each finding, provide severity, affected source location, credible impact, sanitized evidence, recommended action, disposition and retest status.
- Separate confirmed issues, open questions and areas outside the review. Give a release recommendation and identify any remaining blockers. Return the report privately to the owner.
