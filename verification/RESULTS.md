# Priva verification

This report covers the preview. See the [Beta verification report](beta/README.md) for the newer build. The [extended acceptance report](ACCEPTANCE.md) covers the subsequent device matrix, recovery tests, release checks and measured performance. All verification uses invented data. No personal login is required.

| Target | Configuration | Coverage |
|---|---|---|
| Infinix X670 | Android 13, API 33, 1080×2400, 480 dpi, about 8 GB RAM, 4 KiB pages | Physical device over wireless ADB |
| Priva_API36 | Android 16 Google APIs x86_64 | 1120×800 at 180 dpi with 4 KiB pages, animations disabled |
| JVM | JDK 17 | Format, validation, storage context and merge unit tests |
| Python | Independent cryptography implementation | Fixed v1 vector, exact Unicode, multiline text, modified tag |

## Recorded on 15 December 2026

| Check | Result | Evidence and limits |
|---|---|---|
| JVM test suite | 6 passed | Format preflight, bad tags and passphrases, duplicate keys and record IDs, bounds, search exclusions, aliases, Unicode, nonce changes, merge decisions and local contexts |
| Independent Python reader | Passed | Opened the fixed vector, Kotlin JVM writer and both Android writers. All fields matched. Each changed tag failed authentication. |
| Infinix nativeFormat | Passed | Argon2Kt read the independent vector and generated a fresh encrypted file. Verified FLAG_SECURE. |
| Infinix storage | Passed | Create, replace, stale write rejection, interrupted AtomicFile staging, unlock, verified MediaStore publication, rotation, old phrase rejected and new phrase accepted. Checked disk for synthetic strings. |
| Infinix journey | Passed | First launch, create, Google account entry, favorite, mixed merge, light and dark vault, developer detail, reveal, direct lock, lifecycle background, reauthentication, Test-only update and deletion. |
| Offline boundary | Passed static checks | Debug APK and unsigned optimized release APK target 36 with minimum 33, no network permissions, disabled backup, explicit exclusions and one exported launcher. AndroidX adds a signature permission for internal receivers. |
| Native packaging | Passed static checks | Both APKs’ ZIP alignment and all six arm64-v8a and x86_64 ELF LOAD alignments passed. |
| Expanded empty states | Passed after correction | Android 13 instrumented at 960×680 dp. Empty vault and filtered results no longer ask for an impossible selection. Clear filters remained reachable at 200% font scale. |
| API 36 emulator | Passed on retry | Native encrypted round trip, secure window flag, interrupted staging, verified Downloads publication, passphrase rotation, two-pane account journey, background lock, reauthentication, reveal reset, developer edit and delete. |
| Release build | Passed | Release Kotlin compile, fatal lint checks, R8, resource shrinking, unsigned APK packaging and static APK validation. |
| Infinix cleanup | Complete | Synthetic exports, test installation data and instrumentation APK removed. Debug app retained. Subsequent updates used an in-place installation. |

The test suite used an isolated debug application ID and did not toggle the physical phone’s connection, lock enrollment or accessibility settings. The user’s system font scale was 0.85. The PNG previews come from Android view drawing in test code using only generated data. Secure window policy remained on. These previews exclude the operating system bars.

### Defects found during verification

- The original material dependency restricted expressive APIs. The project now pins a compatible Material 3 build in the version catalog. Review that pre-release dependency before distribution.
- An ambiguous icon source included both mirrored and nonmirrored definitions. Kept the mirrored Article icon.
- The first journey test failed to locate the visible Add label in the merged tree. Added an explicit accessible name and verified the control with a content-description lookup.

## Extended tests

The [follow-up report](ACCEPTANCE.md) records 27 successful method runs across API levels 33 through 37 after retries, including bidirectional device recovery, 16 KiB Android 17 with compatibility mode off, TalkBack-enabled cross-app paste and interruption checks. One performance target was missed in the QA measurements. See the [method results](instrumentation.csv) and [50-trial data](timings/infinix-api33.csv).

## Release gates

The following require further evidence before distribution.

- Independent cryptographic and platform review. Confirm dependency and icon permissions for the actual release artifacts.
- Complete the acceptance matrix on physical devices, including Android 16 with strong biometrics and a second OEM. Check 16 KiB ARM64 hardware and Android 16 QPR2 migration exclusions. The extended report distinguishes each emulator’s tested paths.
- Real enrollment changes and hardware-backed key invalidation. OEM backup and device transfer. Interruption and low-storage injection at every storage step.
- Manual TalkBack announcements and clipboard preview behavior with multiple keyboards. Repeat screen-off, Recents and network observations on the distribution build and additional manufacturers.
- Complete the PRD accessibility and predictive Back matrix including gesture cancellation, fold transitions and high font scales.
- Observe the PRD's ten everyday users, five developers and recovery participants. Collect 50 trials on the specified 4 GB Android 13 and physical Android 16 phones, including memory pressure near the payload limit. Investigate the 638.5 ms save p95 on the Infinix QA run.

## Emulator limitations

The first API 36 test processes hit startup timeouts while release compilation and emulator startup overlapped. The logs showed timeouts across Android system applications. After isolating the workloads, native encryption and the workflow suite passed. An unfocused capture during an Android launcher error showed the opaque privacy cover. A fresh foreground run produced the tablet captures and passed again. Do not use these emulator timings as benchmarks.

## Inspect the evidence

The [APK checksums](apks.sha256) identify the final installed debug build and the unsigned optimized build produced after the tablet correction. The new Beta build reuses Gradle output paths. Use the [Beta artifact hashes](beta/artifacts.sha256) for the current outputs. A new build can have different checksums.

The [phone vault](screens/phone.png), [dark mode](screens/dark.png), [developer detail](screens/detail.png), [first launch](screens/welcome.png) and [tablet detail](screens/tablet-detail.png) show synthetic records. The [vectors](vectors/) are encrypted files generated by this preview’s writers with public test credentials. Run the exact comparison and modified-tag checks with the following command from the repository root.

```sh
uv run --with 'cryptography>=44' verification/interop.py verification/vectors/*.priva.json
```

## Final layout correction

The first tablet empty state showed a redundant selection prompt. Empty vaults now use one pane. A nonempty vault with no matches keeps the search pane and gives filter guidance. The final regression test used a 960×680 dp Compose viewport on the Infinix without changing phone display settings. See [empty vault](screens/tablet-empty.png), [no matches](screens/expanded-none.png) and [200% text](screens/expanded-large.png). The visual reviewer marked this fix resolved. The broader Android 16 and phone journeys ran before this last layout correction. The initial instrumentation used the debug variant. The extended suite also drove a test-signed copy of the optimized APK from a separate QA package.
