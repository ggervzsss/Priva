# Priva 1.0.0 Beta

15 December 2026 · Version code 2 · `app.priva.vault` · Android 13 and newer

**Controlled testing with synthetic data only.** No production credential or store publication is included. The [earlier results](../ACCEPTANCE.md) cover the preview. Device testing for Beta and subsequent validation is limited to Android 13 and Android 16 by project decision.

The [physical Android 16 report](X6895.md) covers the Infinix X6895, including real fingerprint unlock, recovery, benchmark results and a separate check of the optimized APK.

## Device timings

The Infinix X670 ran Android 13, API 33, ARM64, 4 KiB pages and approximately 8 GB RAM. Each [QA run](../../app/src/androidTestAcceptance/java/app/priva/vault/AcceptanceTest.kt) used 1,000 synthetic accounts and 50 trials per task. Times include rebuilding the search index on save and unlock. Save covers an edit, authenticated prior snapshot check, durable write, staging authentication and readback. Search includes filtering and sorting. These measurements exclude drawing, interaction and keyboard latency.

| Task | X670 preview p95 | X670 Beta p95 | X6895 Beta p95 | PRD target |
|---|---:|---:|---:|---:|
| Search | 33.39 ms | 23.22 ms | 12.85 ms | <150 ms |
| Save | 638.47 ms | 274.68 ms | 277.20 ms | <500 ms |
| Unlock | 638.53 ms | 660.81 ms | 623.27 ms | <2,000 ms |

Save p95 dropped 57.0% on the X670. The first optimization pass measured 504.04 ms. The second pass streamed record fields in v1 order and avoided reconstructing the prior record list when its authenticated bytes already matched the validated expected snapshot. All writes retain the original AES-GCM and Argon2id settings. A difference in representation triggers a full decode and comparison. The staged copy must authenticate and match the intended serialization before atomic replacement.

A [separate 50-trial run before UI lint corrections](infinix-api33-before-lint.csv) measured 32.20 ms, 277.37 ms and 619.63 ms respectively. A [rerun before disabling downloadable emoji](infinix-api33-before-font-fix.csv) measured 26.91 ms, 269.27 ms and 605.48 ms. The [raw observations](infinix-api33.csv) are from the isolated QA package. Run `python3 verification/beta/performance.py` for the 48th sorted observation in each series. The PRD calls for a 4 GB Android 13 reference phone and a physical Android 16 phone. The [X6895 observations](infinix-api36.csv) cover the Android 16 phone. The 4 GB Android 13 reference is still outstanding.

## Security and integrity

| Check | Evidence and limits |
|---|---|
| Vault replacement | The QA app rejected reads, replacement and creation over a truncated vault. It preserved the damaged bytes. After rotation the previous raw key and an attempted write with it both failed. |
| Retry delay | The phone enforced the fifth-failure hold through process exit. The correct passphrase worked after 31 seconds. A separate test expired only the QA wall deadline, verified the elapsed deadline remained active, and checked the 60, 120, 240 and 300 second steps and cap using simulated expiry. It did not change the phone clock. |
| Capacity | A 4,162,964-byte payload reopened after an oversized replacement failed on the Infinix with a 256 MiB app heap limit. A JVM test filled the 4 MiB allowance exactly including the longest export history and rejected one extra byte. This did not simulate system memory pressure. |
| Export failure | A substitute publisher returned a truncated encrypted stream for verification. The repository rejected it and the original history remained unchanged. This covers the verification branch. Disk exhaustion and interruption at every publication stage need further tests. |
| Format | Ten JVM tests covered strict JSON and bounded structure, v1 ordering, both record types, invalid metadata, altered tags, nonce changes, excessive KDF costs, duplicate IDs, merge choices, exact Unicode and search exclusions. |
| Authentication | Settings asks for the vault passphrase before biometric enrollment. Creating or rotating the vault still offers enrollment immediately. Approval for export is consumed on the first attempt. Undelivered keys are closed on cancellation. See the [security notes](../SECURITY.md) for limits. |
| Platform | The app requests overlay suppression and clears secret text from password accessibility events. The [APK verifier](../check-apk.sh) checks the actual packaged backup and device transfer exclusions, permission allowlist, launcher, min/target SDKs, release debug state, and library alignment. |

## Build and verification

The optimized APK and bundle use version `1.0.0-beta` and code 2. Both production artifacts are unsigned. The local lab APK is a copy signed with the development test key. All 396 original ZIP entries matched byte for byte. The three additional entries are signing metadata. The APK verifier confirmed a single exported launcher, no network permission, an exact permission list, both sets of nine data extraction exclusions, disabled cleartext, no profile installer receiver, release debug state off, 16 KiB ZIP alignment and aligned 64-bit ARM and x86 libraries. Static alignment does not establish runtime compatibility on every device.

The lab APK uses the production package name. Use a disposable installation. An APK signed with a different key cannot update this test installation in place. The preview package `app.priva.vault.debug` has separate storage and does not transfer its vault automatically. No personal vault was opened, cleared, upgraded or migrated in these checks.

The first full release lint run reported seven errors. Six activity lookups now use Compose LocalActivity. The seventh reported a missing receiver at the manifest's removal marker. The merge report confirmed that AndroidX provided this receiver and the merger rejected it. The startup rule later raised the same classpath diagnostic. Explicitly declaring the existing Startup and ProfileInstaller dependencies resolved both diagnostics without suppressions. The packaged manifest is checked separately for the receiver's absence. Final lint reported zero errors and ten warnings. Two concern intentional synchronous retry preference commits on the IO dispatcher. Five suggest preference extension syntax. The others concern the configured window width, a newer Activity dependency, and a higher available target SDK. The PRD sets the current target to 36. Revisit these during the next compatibility pass.

Run from the project root with the SDK configured. The checksums identify this build. Rebuilding or signing again can change them.

```sh
./gradlew --max-workers=2 -PprivaAcceptance :app:assembleAcceptance :app:assembleAcceptanceAndroidTest :app:testDebugUnitTest :app:assembleRelease :app:bundleRelease :app:lintRelease
ANDROID_SDK_ROOT="$HOME/Android/Sdk" verification/check-apk.sh
python3 verification/beta/performance.py
uv run --with 'cryptography>=44' verification/interop.py verification/vectors/*.priva.json verification/beta/vectors/*.priva.json
sha256sum -c verification/beta/artifacts.sha256
```

Use the [device procedures](../ACCEPTANCE.md#reproduction) with the acceptance variant. Run each added test on a clean isolated installation. The [instrumentation log](instrumentation.csv) records each successful method and runner duration. The [transfer files](transfer/) and [writer vectors](vectors/) contain only synthetic fixtures with public test passphrases.

## Device coverage

On the Infinix the QA package and test package were installed separately from the preview. The account, developer, saved-state, restart, theme, idle lock, simulated Back and expanded empty-state checks passed. Secret inputs returned empty accessibility event text and no previous text. The authorization test rejected an invalid vault passphrase before enrollment, refused to reuse a failed export approval and stayed locked after cancellation of an in-flight unlock. Both QA packages were removed and the preview remained installed.

On the Android 16 Google APIs emulator (BE2A.250530.026.F3, x86_64, 4 GiB RAM, 4 KiB pages, 720×1440 at 280 dpi), the QA package verified the native writer, recovered from an interrupted stage, rotated a passphrase and exported to Downloads. Android System UI stopped responding during the first picker run. Choosing Wait on the emulator allowed the picker to proceed. The file from the Infinix restored, exported with fresh authentication and merged twice after a local edit. The Infinix then reopened the returned file in a clean QA install and checked both conflict resolutions. The Python reader independently matched all six records and rejected modified tags. This round trip ran before the Compose activity lookup correction. The phone build with corrected activity lookups also reopened the same returned file. Following the font change, the phone repeated the native, developer and timing tests. No QA UID traffic entries appeared in the before or after samples from Android netstats. The emulator transfer runs used airplane mode. The phone retained its wireless debugging connection.

On the first Android 16 emulator a copy of the optimized preview, signed with the same local key as the Beta lab build, restored the six synthetic records. Installing Beta over that preview without clearing application data preserved the account and Production group across cold unlock. This upgrade check preceded the font initializer removal.

## Offline validation

The initial optimized build omitted internet permissions, but a reconnect on the first Android 16 emulator still produced 2,929,237 received bytes and 28,163 transmitted bytes attributed to Priva (UID 10218). The tagged totals matched Android's overall UID counters. Google Play services logged an EmojiCompat query, a font directory download and a font file download during the same window. The merged APK included the automatic AndroidX initializer. These observations were consistent with a delegated font fetch. They do not establish the contents of every packet. This build was superseded.

The final APK and app bundle exclude EmojiCompatInitializer. The APK check fails if it returns. Priva relies on installed emoji glyphs. [Android documents the default provider behavior](https://developer.android.com/develop/ui/views/text-and-emoji/emoji2). The first startup on a fresh API 36 emulator began before the default network was available. The network was available by the post-launch sample. A separate cold launch confirmed a default network both before and after, and left the app visible for 32 seconds. Neither sample showed a traffic history or byte count for Priva. The only matching post-launch entry was the foreground counter-set selection for UID 10216.

The emulator also had system-service timeouts. The first DocumentsUI selection timed out and the next attempt returned to the launcher. A subsequent attempt reached restore but failed to create a vault. PackageManager reported ceDataInode=0 for this installation. ContextImpl reported that its private data directory was missing. The UI showed a save error. This is a failed device run. Reinstalling the synthetic package on that emulator provisioned private storage (UID 10219). The offline restore and clipboard test then passed. The optimized app preserved the prior password through a killed edit, locked on sleep during reveal and returned masked after authentication.

The online unlock test on UID 10219 confirmed an active default network before and after the test. The post-unlock poll after 36 seconds showed the foreground counter-set selection only. No matching traffic bytes appeared. The device's FontLog included general emoji queries, requests from Messaging and a metadata lookup for the installed package. No new font download was attributed to the corrected Priva UID in this sample. The local transport returned “Backup is not allowed” for Priva. No tested phrase, identifier, password or edited credential was found in the sampled emulator logs. These are snapshots of Android accounting and logs. They cannot establish absence of all possible traffic or disclosures.

Repeat `verification/beta/network-sample.sh emulator-PORT` before and after launching the app on a clean online emulator. It samples only the release package's UID and reports a system-wide count of matching font log lines. Investigate the originating package separately for any provider activity. Capture first launch before installing other test apps. Run the offline restore with the synthetic file and repeat the online test after a cold unlock.

## Final emulator retest

The corrected optimized APK passed the TalkBack and touch exploration test. Android pasted the identifier, password and Production value into another app. The replacements survived, the vault required reauthentication on return, and secrets were masked. This automated run does not evaluate spoken feedback.

The final QA build repeated native cryptography, interrupted staging, rotation and the picker restore with two merges. The emulator needed a manual tap on the synthetic download during the picker test. The Python reader compared the [final export](transfer/api36-final.priva.json) with the original phone records and rejected a modified tag. The [method log](instrumentation.csv) distinguishes the 15 earlier phone checks and upgrade from the three Android 13 checks after the font change and eight final Android 16 checks. The phone rerun preceded explicit declarations of two already-present AndroidX dependencies. The test fixture round trips span the same v1 format.

On the disposable Android 16 emulator, one simulated fingerprint was registered. The app requested the current vault passphrase and the Android biometric prompt before enabling unlock. An unregistered fingerprint produced “Not recognized”. Cancelling offered the passphrase. The registered fingerprint reopened the vault. Adding a second fingerprint then caused biometric unlock to fail closed, and the passphrase reopened the original account and Production group. The sensor reported two enrolled prints, two successful cryptographic operations and one rejection. No physical lock or enrollment settings were changed.

**Known usability issue.** The biometric button remains visible after the enrollment change because the saved wrapper still exists. The attempt returns to the passphrase. Disable biometric unlock in Settings and enable it again to create a new wrapper. Physical enrollment changes and key invalidation remain unverified. The X6895 passed ordinary fingerprint enablement, cold unlock and passphrase fallback.

## Remaining release requirements

- Obtain independent cryptographic and platform review, review the dependency inventory including experimental Material components, and confirm final asset permissions. The catalog uses local monograms. See the [inventory](../ASSETS.md).
- Test physical enrollment changes, biometric-only export recovery, a second manufacturer, ARM64 with 16 KiB pages, Android 16 QPR2 migration, and OEM transfer tools.
- Complete the 4 GB Android 13 benchmark, low-storage and memory-pressure tests, and recover after interruption at each write and publication step.
- Verify spoken feedback, keyboard previews, physical predictive Back gestures, resizing, fold transitions, and the PRD participant tasks with the nominated users.
- Sign and verify the distribution build using the owner's release credentials. Target 36 meets the [published phone target requirement](https://support.google.com/googleplay/android-developer/answer/11926878). Recheck policy at submission.
