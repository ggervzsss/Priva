# Extended acceptance checks

Recorded on 15 December 2026. The [instrumentation results](instrumentation.csv) list the successful method runs by Android API and tested package. Runner time covers the whole test method, including synchronization. Interrupted attempts are documented below. See the [release gates](RESULTS.md#release-gates) before considering distribution.

The acceptance variant uses `app.priva.vault.acceptance` and is labeled Priva QA. Its test APK uses `app.priva.vault.acceptance.test`. It shares production sources with the normal builds. These tests use synthetic records only. Keep the QA variant disposable. The ordinary preview and release vaults must never be used to run the instrumentation suite.

## Reproduction

Build with the SDK and JDK described in the [project instructions](../README.md).

```sh
./gradlew -PprivaAcceptance --max-workers=2 :app:assembleAcceptance :app:assembleAcceptanceAndroidTest
adb -s "$DEVICE" install app/build/outputs/apk/acceptance/app-acceptance.apk
adb -s "$DEVICE" install app/build/outputs/apk/androidTest/acceptance/app-acceptance-androidTest.apk
adb -s "$DEVICE" shell am instrument -w -e class 'app.priva.vault.AcceptanceTest#outbound' app.priva.vault.acceptance.test/androidx.test.runner.AndroidJUnitRunner
```

Run each test on a clean QA installation, except for the intentional pairs below. Check for `OK (1 test)` in the instrumentation output. A shell exit code alone does not establish success.

- [AcceptanceTest](../app/src/androidTestAcceptance/java/app/priva/vault/AcceptanceTest.kt) runs storage and cryptography without opening an activity. Run `limits` and then `afterDelay` in a fresh process after 31 seconds. Run `timings` separately. It writes only nanosecond counts, trial numbers and the API level to `cache/timings.csv`.
- [FlowTest](../app/src/androidTestAcceptance/java/app/priva/vault/FlowTest.kt) runs the account, developer, navigation, theme and transfer workflows. Run `accounts` and then `restart` without removing the QA vault. The Back test injects progress and cancellation into AndroidX dispatch, without a hardware gesture. The editor test reads only a synthetic activity state bundle.
- For the two-way transfer, copy the first device’s QA `cache/outgoing.priva.json` into the emulator’s local Downloads as `PrivaQA.priva.json`. Index this single file so it appears in DocumentsUI. Run `FlowTest#transfer` on that emulator. Its QA `cache/publication` identifies the file written under Downloads/Priva. Copy those encrypted bytes into `cache/incoming.priva.json` on a clean first-device QA installation and run `AcceptanceTest#inbound`. The return leg tests the reader, storage and conflict logic directly.
- [ReleaseTest](../app/src/androidTestAcceptance/java/app/priva/vault/ReleaseTest.kt) drives the release package externally using Android accessibility nodes on a disposable emulator. Install the optimized release APK signed with a local test key alongside both QA packages. Start with an empty release install and the same indexed synthetic download. Pass `-e disposable yes` to the runner. The clipboard case replaces the emulator clipboard. Run `cold` after force-stopping the synthetic release app. Never point this at a personal installation.

The two application IDs separate the source vault from the paste destination. The UI test checks accessibility nodes and performs a real Android paste. After the initial restore, force-stop the release package before each of the optional methods. Run `withTalkBack` with TalkBack and touch exploration active on the disposable emulator. Run `killedEditor` to interrupt an edit and put the emulator to sleep during a reveal. Spoken feedback, the keyboard's own clipboard history and external screen readers require separate observation.

## Infinix X670 on Android 13

The physical test used wireless ADB, API 33, a 4 KiB page size, roughly 8 GB RAM and the QA build. It left Wi-Fi, cellular, lock enrollment, clipboard contents and display settings under the device owner's control.

| Test | Result | Scope |
|---|---|---|
| outbound | Pass | Two fresh exports of the same six records and timestamp had different salts, IVs and ciphertexts. Both restored exactly. |
| accounts and restart | Pass | Created two Google logins, Meralco and a custom service through the picker. Reviewed a duplicate, edited the original, deleted the second, restarted in a separate process, unlocked, verified persistence, searched by alias and cleared search on lock. |
| developers | Pass | Entered matching Brevo names in Production and Test with multiline Unicode, equals signs and spaces. Checked copy labels and hidden semantics, the 10-second reveal timeout, absence of sample strings in the saved activity bundle, and locking during an unsaved edit. |
| backAndTheme | Pass | Dark dynamic color, solid surfaces, reduced motion, dispatched Back cancellation, keep editing, discard, light dynamic color, activity recreation, 30-second idle lock. |
| limits and afterDelay | Pass | Wrote a 4,162,964-byte payload under a 256 MiB Java heap cap. Oversize mutation rejected and previous vault unlocked. Five failures caused a delay that rejected a valid phrase immediately. After 31 seconds the valid phrase opened the vault in another process. |

The first service-picker test matched both editable search text and the result. Scoping the test to noneditable click targets resolved this harness issue. All three affected workflows passed on the rerun.

### Performance observations

[Raw Infinix timings](timings/infinix-api33.csv) include all 50 trials using 1,000 synthetic logins. p95 uses the 48th sorted observation. Each trial unlocks and rebuilds the index, searches for a term shared by every entry, sorts and partitions the results, then changes one title, rebuilds the index and saves through the repository. Timings exclude rendering, keyboard interaction and launch. The search operation mirrors the UI algorithm. These are diagnostic measurements on an 8 GB phone with a debuggable app. The release benchmark on the specified 4 GB device is still open.

| Operation | p95 | PRD target | Observation |
|---|---:|---:|---|
| Search | 33.4 ms | <150 ms | Within target |
| Save | 638.5 ms | <500 ms | Above target |
| Passphrase unlock | 638.5 ms | <2,000 ms | Within target |

Profile validation, serialization, encryption, disk sync and the authenticated staging check separately on a release-equivalent build before deciding how to reduce save time. Keep the KDF parameters and atomic write guarantees intact.

## Android 16 and cross-device recovery

The Android 16 Google APIs emulator used x86_64, 4 KiB pages, 720×1440 pixels at 280 dpi and 4 GiB configured RAM for the successful transfer and release checks. The release tests exercised a copy of the 1.0.0-preview optimized APK signed with the local debug key. This kept the original unsigned APK intact. The QA driver and release target used distinct UIDs.

| Test | Result | Scope |
|---|---|---|
| Android 13 → 16 → 13 | Pass | The Infinix generated the encrypted file. Android 16 opened it in a clean QA installation, wrote a new local vault, reopened it and produced a verified MediaStore download. The phone opened this second file on a clean QA installation. Both directions preserved all six records. |
| Conflict rules | Pass | On the phone two repeat merges retained a local password edit. Five identical entries were detected, Keep both assigned a different ID and explicit replacement persisted after unlock. |
| System picker and fresh restore | Pass | In airplane mode the Android 16 QA app selected the phone file through DocumentsUI, entered the backup phrase, reviewed the records, chose a new phrase, and verified exact equality. The UI exported again with fresh authentication. |
| System picker and existing vault | Pass | Twice selected the phone file after a local edit. Both returns required unlock. Both confirmed imports preserved the edit without adding records. |
| Optimized APK | Pass | Restored the phone file through the picker, opened the account, confirmed the clipboard warning and pasted the exact identifier, password and Production value into an EditText in a second app. Checked sensitive flag and generic label on all three clips. A replacement clip survived the final return. Checked masked return after reauthentication. |
| Cross-app copy with TalkBack | Pass for automation | Confirmed TalkBack and touch exploration were enabled before and after the optimized APK test. Pasted all three values into the separate QA app, reauthenticated after returning, checked the masked state and preserved the newer clipboard. This does not assess spoken feedback. |
| Cold start and screen off | Pass | After a forced process stop, the release package demanded unlock and showed the original items. After the emulator slept and woke, it required unlock again. |
| Interrupted edit and reveal | Pass | Force-stopped the optimized process with an unsaved password change. After unlock, the original credential was intact. Put the emulator to sleep during an explicit reveal. Wake required authentication and returned to a masked detail. |
| Recents | Pass in this configuration | The [Android 16 overview](screens/recents-api36.png) showed an opaque task instead of an unlocked vault. |
| Local backup transport | Pass | Selected Android’s local transport in the disposable emulator. The package result was “Backup is not allowed” even though the aggregate backup command returned success. This does not cover OEM or cross-platform migration. |
| Runtime network and log spot check | No matching traffic or test strings observed | Reconnected the emulator and confirmed an active default network. Forced Android netstats polls after unlock. Release UID 10218 appeared in the UID counter-set map only, with no matching traffic history or byte counters. A logcat search found zero occurrences of the test phrases, first identifier and password, Unicode value fragment or edited password. No packet capture or exhaustive log analysis was performed. |

For a reproducible check of the two writer outputs, run the following from the project root. Both files in [transfer](transfer/) use synthetic data with public test credentials. The independent Python implementation compares all fields in the two record arrays and rejects modified tags.

```sh
uv run --with 'cryptography>=44' verification/interop.py verification/vectors/*.priva.json
```

To reproduce the two-way test separately from the picker, run `outbound`, `forward`, then `inbound` from AcceptanceTest on fresh QA installs. Use the first device’s encrypted output as the second device’s `cache/incoming.priva.json`. Transfer the verified published file back using the same cache filename. The picker test ran independently after this check. The synthetic QA and instrumentation packages were removed from the Infinix. The existing preview remained installed.

## Compatibility and interruptions

The emulator images ran one at a time on x86_64, using a 720×1440 display at 280 dpi. The compatibility runs used Priva QA, with airplane mode enabled and animation scales at zero. The [page-size test procedure](https://developer.android.com/guide/practices/page-sizes) identifies the two properties used to request that Android disable compatibility mode. A successful launch by itself does not confirm both properties.

- Android 14, API 34, UE1A.230829.036.A1, 4 KiB, 4 GiB RAM. Native round trip, secure flag, storage, account workflow and restart passed.
- Android 15, API 35, AE3A.240806.043, 16 KiB. Native round trip, secure flag, interrupted staging, verified export and rotation passed at 2.5 GiB. Both requests to override compatibility mode failed and the properties read back empty. Android stopped the foreground account test under memory pressure. The first 4 GiB retry ended when the emulator’s system_server crashed in the app widget service. A subsequent 136-second attempt failed to find an editor field. The harness now registers simulated semantic clicks with the host activity. These clicks otherwise bypass the activity callback. This keeps idle expiry testable during real waits. No production timeout was changed. The final 4 GiB rerun passed both the account workflow and the fresh-process restart check.
- Android 16, API 36, BE2A.250530.026.F3, 4 KiB. Initial startup timeouts affected multiple system services. The picker initially showed an empty Recent view. Test code was updated to navigate Downloads and handle nodes without text. A clean rerun completed all three selections including the two imports. Early TalkBack attempts were interrupted by emulator shutdowns. The final test distinguished the one-time warning on a fresh install from a repeat copy on the same vault. It passed with the emulator’s Accessibility Suite notification permission denied.
- Android 17, API 37, CP41.260831.015, 16 KiB, 4 GiB RAM. Read back `bionic.linker.16kb.app_compat.enabled=false` and `pm.16kb.app_compat.disabled=true` before installation and again before the final test run. Two fresh encrypted exports round-tripped independently. The 4,162,964-byte write and recovery test passed with a 192 MiB heap cap. Native format and secure flag passed. The optimized app’s local picker restore, exact cross-app pastes, sensitive flag, masked reauthentication and replacement clip passed after a picker timeout on the first run.
- The API 37 Compose driver initially failed inside Espresso 3.5.0 before executing the test. The [AndroidX Test release notes](https://developer.android.com/jetpack/androidx/releases/test) describe the change to InputManager lookup. Pinned Espresso 3.7.0 for instrumentation only and verified the rerun.

## Reproduction notes

Use the [shared device tests](../app/src/androidTest/java/app/priva/vault/DeviceTest.kt) with the QA runner to repeat `nativeFormat` and `storage`. The latter publishes a synthetic backup in Downloads/Priva. These checks used the same native implementation shipped in the app. All acceptance-only code lives in the dedicated androidTestAcceptance source set and remains outside the preview and optimized APKs.

## Reading the results

Each check covers only the listed configuration. The 16 KiB Android 17 run exercised x86_64 libraries. The physical Infinix used ARM64 with 4 KiB pages. Neither establishes ARM64 runtime compatibility on 16 KiB hardware. System image startup and concurrent build activity caused multiple timeouts on this host. No emulator timings are counted toward the PRD performance target.
