# Priva signing and continuity

This workstation uses the alias `priva-release` in `~/.local/share/priva/signing/priva-release.p12`. The encrypted keystore is outside the project. The separate Secret Service item is named **Priva Android release signing (app.priva.vault)**. Its schema is `app.priva.vault.Signing`, with application `app.priva.vault` and alias `priva-release`. The [public certificate](release.der) has SHA-256 fingerprint `e682c1a417a06fe934b92e436e51330dd60ec827d38f0c75c3495de8a9f93fa5`.

**Before distribution, make and verify a protected offline backup of the keystore and an independently protected recovery copy of its password.** Keep both out of the repository and review package. Local keyring storage alone cannot recover from loss of the workstation. Limit access to the signing account. A process running as the same desktop user may have access to an unlocked keyring.

The APK uses this local signing certificate. Existing lab installs under the same ID used a development certificate. Do not uninstall an installation containing wanted data without first verifying a usable encrypted export. The preview ID `app.priva.vault.debug` is separate.

The AAB is signed locally for upload. [Play App Signing](https://developer.android.com/studio/publish/app-signing) can give delivered apps a different certificate. Decide the distribution identity before the first rollout if users need compatible updates across stores or direct APKs. Compare signing fingerprints for the intended update channel. No Play account setup or submission is included.

## Building updates

Run `./gradlew assembleRelease` from a trusted checkout to build, sign and verify `app/build/outputs/signed/release/Priva.apk`. The command works across fresh clones under the same Linux desktop account. Keep the desktop keyring available. Only run builds from code you trust with access to the release identity.

`./gradlew bundleRelease` produces `app/build/outputs/signed/release/Priva.aab` independently. The first bundle build fetches [bundletool 1.18.3](https://github.com/google/bundletool/releases/tag/1.18.3) with curl and verifies its SHA-256 before caching it in `~/.cache/priva/`. For offline builds, prime the cache once or point `BUNDLETOOL` at the same verified all-in-one JAR. APK builds do not need bundletool.

Gradle supplies the packaged artifact and the version from [app/build.gradle.kts](../../app/build.gradle.kts). The helper checks the pinned identity and packaged version, verifies the signature and compares the signed payload to the unsigned input before replacing the corresponding file. Only use the result of a successful build. A failed build can leave a previous verified output in place. Archive anything you want to retain before rebuilding or cleaning. The historical `releases/1.0.0/` archive is separate.

For a new published update, increase `versionCode` and set `versionName` in `defaultConfig` before building. Local builds keep those values unchanged. Use the same application ID and signing identity as the installed copy. See [Android versioning](https://developer.android.com/studio/publish/versioning).

## Another Linux workstation

1. Install JDK 17, Android SDK Platform 37.1, Build Tools 36.0.0 and the project's Android build dependencies. Use `~/Android/Sdk`, configure `ANDROID_HOME`, or set `sdk.dir` in local.properties. Use Bash, unzip, binutils, curl and system Python 3 with PyGObject and libsecret (`python3-gi` and `gir1.2-secret-1` on Ubuntu). Use an active desktop Secret Service session.
2. Restore the original encrypted PKCS#12 keystore from your protected backup to the path above. The signing directory and file must belong to your account with modes 700 and 600 respectively. Restore its password separately into the desktop keyring with the schema and attributes above. Never put the password in a command argument, environment variable or project file.
3. Run `verification/stable/sign.py --check-key` to verify the local identity without building. Missing credentials or a certificate mismatch stop signing. The helper never creates a replacement identity. It uses an anonymous file descriptor for password transfer to the signing tools.

For optional local split validation after building both artifacts, set `ANDROID_SDK_ROOT` to the correct SDK and run `verification/stable/sign.py --splits`. Samples go under `app/build/outputs/validation/Priva/`. Archive previous samples before repeating this check.
