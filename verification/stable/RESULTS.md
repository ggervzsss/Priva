# Priva 1.0.0 (4) release evidence

15–16 December 2026 · Android 13 and 16 only · app.priva.vault

**Status** — locally built for release verification. The independent human review is pending. No external submission, Play configuration or rollout was performed. Optional checks remain deferred. See the [review request](REVIEW.md) and the [signed artifact hashes](artifacts.sha256).

## Signing and packaging

- The Gradle build completed with JDK 17, Gradle 8.14.3 and AGP 8.13.2. The release APK and bundle use min SDK 33 and target 36. Eleven JVM tests passed. Release lint reported zero errors and ten warnings about preferences, target SDK, dependency versions and layout measurement.
- A fresh 4,096-bit RSA signing key was created for the first release. The public certificate is self-signed, valid through 15 December 2066, and has SHA-256 fingerprint `e682c1a417a06fe934b92e436e51330dd60ec827d38f0c75c3495de8a9f93fa5`. Private key material and the password are excluded.
- The APK passed v3 signature verification with one matching signer. The AAB passed strict JAR verification with the specific alias in the local keystore. All 396 original APK entries and 403 original AAB entries matched byte for byte after signing. An interrupted signing run was discarded before verification and both files were built from the original unsigned inputs.
- Both unsigned and signed APKs passed [the package checks](../check-apk.sh). These include the permission allowlist, launcher, debug state, backup and device transfer exclusions, 16 KB ZIP alignment and all LOAD segments of the packaged 64-bit libraries.
- Bundletool 1.18.3 validated the AAB. Its configuration requests `PAGE_ALIGNMENT_16K`. Bundletool generated local deliveries for API 33 ARM64, API 36 ARM64 and API 36 x86_64. Each contained four APKs. All passed the signing certificate and ZIP alignment checks. For each ABI, libargon2jni.so, libargon2native.so and libandroidx.graphics.path.so matched the alignment-checked native bytes from the standalone APK.
- The ARM64 split installations cold-launched on the Infinix X670 (Android 13) and X6895 (Android 16). Each accepted the standalone signed APK over the existing split install and cold-launched again. Each temporary installation was removed. Both phones use 4 KiB pages. These same-version lab updates establish local signing continuity. Play delivery may use a different certificate.

## Scope

No external reviewer has evaluated this build. The [RC1 process recovery matrix](../rc1/recovery.csv) and [earlier biometric and workflow checks](../rc1/instrumentation.csv) are historical evidence. This release pass focuses on signing, delivery and page-size compatibility. It does not repeat deferred usability, low-storage, manufacturer or enrollment-change testing.

## Android 16 with 16 KiB pages

The disposable Google APIs x86_64 image used Android 16 API 36, revision 7, build BE2A.250530.026.F3 (13894323). The [Android page-size procedure](https://developer.android.com/guide/practices/page-sizes) was applied on this emulator only. Before installation and again after the QA run, the values were 16384, false and true respectively.

```sh
adb -s "$SERIAL" shell getconf PAGE_SIZE
adb -s "$SERIAL" shell getprop bionic.linker.16kb.app_compat.enabled
adb -s "$SERIAL" shell getprop pm.16kb.app_compat.disabled
```

The QA native-format test restored and rewrote the public fixture using the shipped Argon2 implementation. The separate Python reader decoded both [the native output](vectors/android16-16k.priva.json) and [JVM output](vectors/jvm.priva.json) exactly and rejected modified authentication tags. Repeat with `uv run --with 'cryptography>=44' verification/interop.py verification/stable/vectors/*.priva.json` from the project root. This comparison does not constitute an independent human cryptographic review.

The storage run verified a saved mutation, stale write rejection, interrupted staging, publication, passphrase rotation and old-phrase rejection. The outbound test checked independent salts, nonces, ciphertext and both round trips. The signed x86_64 splits restored that six-record file from Downloads via the system picker. The release test verified the exact login identifier, password and named developer value on paste in the QA application, including reauthentication and remasking.

The initial emulator remained offline and was restarted with software graphics. Multiple emulator services reported startup timeouts. Android stopped one QA process for failing to complete startup before the storage assertions ran. The same binary passed the retry. No timeout thresholds or cryptographic parameters were relaxed. These runs establish functional evidence on x86_64 only. ARM64 16 KiB hardware was not exercised. Emulator timings are unsuitable as performance evidence.

After a force-stop the split installation cold-launched locked, authenticated with the test vault passphrase and displayed the Personal and Production entries. The standalone release APK then replaced the split installation in place. It passed the same cold unlock and record checks. The final page-size and compatibility readings matched the pre-installation values byte for byte. The [run summary](runtime.csv) records each attempt.
