# Priva 1.0.0-rc.1 verification

15 December 2026 · version code 3 · Android 13 and 16 only

This candidate is for controlled testing with synthetic data. It retains the v1 vault and backup formats. Both physical phones use ARM64 and 4 KiB pages. Tests used the isolated acceptance ID on the Infinix X670 (API 33) and X6895 (API 36). The Android 13 preview was excluded from testing.

## Interruption and recovery

All 32 forced process deaths passed, 16 on each phone. The [results](recovery.csv) also include two fault-injection tests per phone. Each interruption writes a checkpoint name to the QA cache, terminates the QA process and requires a second process to inspect the disk state. Recovery runs cleanup twice and checks the resulting data and metadata. The runner never counts a stopped process alone as a pass.

| Operation | Verified after restart on each phone |
|---|---|
| First vault | Stopping at staging, sync or authentication leaves no committed vault. Creation can be retried. After commit the full vault opens. |
| Import with one explicit replacement | Before commit the original six records and revision remain. After commit only the chosen update is present and the revision advances. |
| Passphrase rotation | At all three pre-commit stops only the old phrase opens the vault. At the post-commit stop only the new phrase works. |
| Encrypted export | A pending row exists at insertion, after writing and after verification. Cleanup removes it. After publication the authenticated six-record backup survives with the previous vault history intact. |

The fault tests inject an I/O exception, corrupt staged bytes and cancel before commit. They verify the old vault remains usable and a retry succeeds. They also cancel at pending and verified export boundaries, simulate write failure and fail history recording after publication. An actual full disk, loss of power or device reboot was not simulated.

The first duplicate-filename check failed on both phones. The provider applied a suffix on publication. Both backups authenticated independently, but the app reported the same name twice. RC1 reads the published name from the returned URI and uses a generic confirmation if the provider cannot return metadata. The rerun verified two distinct reported names, decrypted both downloads and checked history after reopening. The X6895 completed the final publication test after the QA activity was brought to the foreground. No battery settings were changed.

## Reproduction

Run from the project root with a disposable QA installation. The driver checks the SDK and refuses a pre-existing acceptance package. It clears only its own new QA data between scenarios and removes its installs on exit.

```sh
./gradlew -PprivaAcceptance :app:assembleAcceptance :app:assembleAcceptanceAndroidTest :app:testDebugUnitTest
verification/rc1/recovery.sh "$SERIAL" > recovery-local.csv
```

On devices that suspend background instrumentation, bring the QA activity to the foreground during a stalled publication test with `adb -s "$SERIAL" shell am start -W -n app.priva.vault.acceptance/app.priva.vault.MainActivity`. See [RecoveryTest](../../app/src/androidTestAcceptance/java/app/priva/vault/RecoveryTest.kt) and [FlowTest](../../app/src/androidTestAcceptance/java/app/priva/vault/FlowTest.kt). Fingerprint methods require an enrolled owner present and a fresh QA vault. Execute fingerprintSetup and fingerprintRecovery separately without clearing data between them.

The [Gradle 8.14.3 release checksums](https://gradle.org/release-checksums/) match the checked-in wrapper JAR and the distribution pin. [Gradle's distribution check](https://docs.gradle.org/8.14/userguide/gradle_wrapper.html) applies to new downloads. The build used the local dependency cache.

## Performance

Each QA run exercises 1,000 synthetic accounts and 50 trials per task. Times in milliseconds are the 48th sorted observation. Save includes index construction, prior snapshot authentication, writing, sync, staged authentication and committed-byte verification. These timings exclude presentation and keyboard latency.

| Phone and run | Search p95 | Save p95 | Unlock p95 |
|---|---:|---:|---:|
| PRD threshold | <150 | <500 | <2,000 |
| [X670 before optimization](api33-before.csv) | 56.02 | 560.84 | 920.78 |
| [X670 before optimization, repeat](api33-before-repeat.csv) | 32.70 | 580.89 | 931.21 |
| [X670 before optimization, Beta background method](api33-before-background.csv) | 28.25 | 477.65 | 865.38 |
| [X670 optimized](api33.csv) | 52.54 | 472.63 | 1,025.16 |
| [X670 optimized, repeat](api33-repeat.csv) | 46.31 | 458.88 | 983.66 |
| [X6895 before optimization](api36-before.csv) | 12.41 | 236.60 | 502.76 |
| [X6895 optimized](api36.csv) | 14.56 | 225.61 | 760.27 |

All except the explicitly marked background run start the QA activity once the synthetic vault exists. Load and scheduling varied. The X670 has about 8 GB of RAM. The PRD's 4 GB Android 13 reference remains untested.

A record now remembers only whether its immutable fields passed validation. A copy begins unchecked. Mutable-backed variable lists, duplicate record IDs, schema constraints and authentication checks still run on each write. The JVM tests cover invalid copies, changes to a backing list and refusal to reuse cleared keys.

## Fingerprint and fallback

On the X6895 the owner completed biometric setup with a synthetic vault. Android reported a cryptographic strong biometric request. The test checked the 60-byte wrapper, stopped the app and started a separate process in a locked state. Biometric unlock opened the correct item without export approval. A second authentication approved a single encrypted export. The test read the published file, verified the record using the backup phrase, removed the test file, rotated the vault passphrase, verified removal of the biometric shortcut and reopened the record. No enrollment settings were changed.

The owner-assisted test preceded the optimization to record validation. The two automated fallback tests on the final build exercise a missing key and short and long wrappers, with passphrase recovery. They do not establish the behavior of a real physical enrollment change. Changing the user's fingerprint enrollment is outside this test.

## Automated checks and optimized APK

The [instrumentation log](instrumentation.csv) separates 33 passing method runs on the final QA code from the two earlier owner-assisted methods. Both phones passed accounts, restart, developer environments, input and saved-state protection, simulated Back cancellation, appearance, idle lock, retry deadlines, stale and damaged vaults, oversized changes, failed publication, native cryptography and single-use export approval. The 250-record near-limit vault reopened after rejection of the oversized replacement and the fifth-failure delay. Eleven JVM tests passed.

The X670 created the [outbound file](transfer/api33.priva.json). The X6895 restored it into a clean vault and published a [return file](transfer/api36.priva.json) through MediaStore. The X670 restored that file into a fresh vault. Two default merges preserved an edit. The test also exercised keeping both versions and explicitly replacing the edit. The [independent Python reader](../interop.py) matched all six records and rejected altered authentication tags. This exchange used the QA cache for transport between phones. The system picker was outside this run.

On the X6895 the development-signed, optimized Beta saved a synthetic GitHub account. Installing the optimized RC1 in place preserved the app UID. The first launch was locked. The identifier was masked in the list, and the exact identifier and password matched after unlock and deliberate reveal. The password masked itself again. Marking the item as a favorite survived force-stop and cold reauthentication. No test phrase, password or identifier matched in 395 sampled UID log lines. On an active network the UID had a foreground counter-set entry with no matching traffic bytes in the sampled Android accounting. These observations cannot rule out all leaks. This was a lab signature upgrade, separate from a production signing check. All temporary installations were removed.

The [APK verifier](../check-apk.sh) checked the packaged ID, version, launcher, permissions, debug state, cloud and transfer exclusions, 64-bit native library presence and alignment. Both APKs passed. All 396 original ZIP entries in the unsigned release matched the lab copy byte for byte. Only three signing metadata files were added. The lab APK passed v3 verification, and the unsigned bundle passed ZIP integrity checks. See [artifact hashes](artifacts.sha256).

Release lint completed with zero errors and ten warnings. Two suggest asynchronous preference writes where Priva intentionally commits retry state on the I/O dispatcher. Five suggest Kotlin extension methods. The remaining three concern target API, Activity Compose version and responsive width measurement. No checks were suppressed as part of RC1. The target remains API 36.

## Before stable distribution

- Arrange independent cryptographic and platform review, including recovery behavior, key handling and dependencies. Review experimental Material components and [asset permissions](../ASSETS.md).
- Verify real fingerprint enrollment changes on disposable hardware. Repeat owner-assisted export on the final distribution build. Verify low-storage and system memory pressure, OS migration and transfer exclusions on supported OEM tools.
- Complete the 4 GB Android 13 benchmark and cover another manufacturer and 16 KiB ARM64 hardware on Android 16. Both phones here used 4 KiB pages.
- Complete spoken accessibility, physical gestures, keyboard preview and participant checks from the PRD. See [Beta follow-up items](../beta/README.md).
- Sign with the owner's release credentials, validate the distribution build and repeat upgrades through the intended delivery channel. No production key or publication was used.
