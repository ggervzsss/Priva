# Priva 1.5.2 · Performance & Responsiveness

18 December 2026, Android version code 20, target SDK 36. Device checks used only the Infinix HOT 70 (X6895, Android 16, user 0). All measurements used synthetic data in the isolated acceptance package.

## What changed

All, Favorites, Accounts, Secrets and the individual categories now share organized rows. Grouped and individual layouts build their own sections on demand. Search scans a list sorted once per record snapshot. The current query still filters individual records, including provider matches. The index keeps no search history. Opening a service group again reuses its member order.

Switch tabs and return to Accounts to find the last category. Tap Accounts a second time or tap × to return to all categories. The app remembers list positions separately for tabs, categories and service groups. The navigation tree holds the index and scroll offset for each visited list. Changing records or toggling grouping resets the positions. Removing the active category falls back to all accounts.

The cache lives in the unlocked navigation tree. It holds references to existing records and does not duplicate passwords or variable values. Successful edits, imports and deletes replace the record snapshot. When another authenticated activity saves a change, Priva refreshes the vault and replaces the navigation tree. Locking drops the unlocked tree and the session search index. This releases references for garbage collection without promising immediate erasure of managed memory. The vault and backup formats, encryption, authentication and inactivity rules are unchanged.

## HOT 70 measurements

Each cell shows the median in milliseconds for 1.5.1 followed by 1.5.2. The filter column covers the entire five-filter cycle. Search covers four consecutive queries. Times measure data processing only.

| Entries | Build groups and open All | Revisit five filters | Search four times |
| ---: | ---: | ---: | ---: |
| 100 | 3.67 → 6.46 | 3.39 → 0.046 | 5.60 → 6.18 |
| 500 | 12.56 → 12.06 | 12.03 → 0.021 | 24.89 → 4.86 |
| 1,000 | 23.28 → 17.71 | 23.75 → 0.019 | 51.63 → 5.90 |
| 2,000 | 46.04 → 28.66 | 52.99 → 0.021 | 92.33 → 13.85 |

At 100 entries, the first build of the list and the four searches were slower in this run. A [second run](1.5.2-repeat.csv) also showed this small-vault cost (6.07 ms for the first list and 6.04 ms for four searches). Repeated filter work fell at every size. The largest gains came from reusing completed work. At 2,000 entries, the 95th percentile for five warm filters was 55.77 → 0.031 ms and the four queries took 94.88 → 15.02 ms. These measurements exclude unlock, the keyboard and rendering.

At 2,000 entries, the median allocation counter delta across the filter and search operations fell from 13.25 MB to 0.30 MB. The median used Java heap sampled afterward rose from 9.97 MB to 12.12 MB. These process-wide samples include temporary objects, test overhead and garbage collection effects. They cannot isolate retained cache size.

### Frame timing

The secure, light-theme Liquid Glass window ran four cycles of switching to Accounts and Secrets, scrolling, returning to All and opening and closing Settings with 1,000 entries. The recorder ran on a separate thread. Neither comparison run dropped frame reports.

| QA version | Frames reported | Median total | p95 total | Median draw |
| --- | ---: | ---: | ---: | ---: |
| [1.5.1](1.5.1-frames.csv) | 1,728 | 14.53 ms | 19.48 ms | 4.33 ms |
| [1.5.2](1.5.2-frames.csv) | 1,786 | 14.34 ms | 19.47 ms | 4.35 ms |

Rendering times were similar. The sample does not establish a higher frame rate. These are diagnostic runs on debuggable builds. An initial test used the wrong accessibility label for Secrets. A preliminary main-thread recorder dropped reports. Both issues were corrected before the comparison.

### Reproduce

Use [BrowsePerformanceTest](../../app/src/androidTestAcceptance/java/app/priva/vault/BrowsePerformanceTest.kt) in the isolated [acceptance package](../ACCEPTANCE.md). For the baseline, add just the benchmark source to the revised 1.5.1 checkout. Run the same methods on 1.5.2. Collect only the QA files `cache/browse.csv` and `cache/frames.csv`. Never use personal records.

For each size, the test builds a new group index from the same fixture per trial, opens All and primes the filters. It then times Accounts → Banking → Favorites → Secrets → All, followed by four searches including the first creation of the alphabetical search order. Five warm-up trials precede 20 measured trials. Use the middle pair for the median and the 19th sorted observation for p95. Raw values are nanoseconds and bytes in [1.5.1](1.5.1-browse.csv) and [1.5.2](1.5.2-browse.csv).

## Navigation and flicker

The first 1.5.2 candidate left a light background visible for three consecutive samples when selecting Google from **Choose a service**. The window retained focus and the privacy cover stayed hidden. The outgoing picker had already been removed while the replacement form used the delayed page fade. [Step](../../app/src/main/java/app/priva/vault/Motion.kt) now shows the next step at full opacity with a 16 dp slide over 160 ms. The previous password field is still disposed immediately. Reduced motion skips the slide.

[WindowPrivacyTest#navigationContinuity](../../app/src/androidTestAcceptance/java/app/priva/vault/WindowPrivacyTest.kt) exercised 18 transitions with synthetic records. The QA test advanced the animation clock in 16 ms increments and sampled the light-themed content view 16 times per action. Each sample checked for both dark foreground pixels and a light background. The secure window flag stayed on. The test kept no images.

| Path | Actions | Blank samples before | Blank samples after |
| --- | ---: | ---: | ---: |
| Accounts, open and choose a category | 3 | 0 | 0 |
| Group, detail, Back twice, All | 5 | 0 | 0 |
| Settings and Back | 2 | 0 | 0 |
| Add, Account, Google, discard prompt, return to picker, leave picker | 6 | 3 | 0 |
| Open and close the password generator | 2 | 0 | 0 |

[WindowTrace](../../app/src/androidTestAcceptance/java/app/priva/vault/WindowTrace.kt) also observed window focus and cover visibility during actual draws. Across [27 recorded sequences](continuity.csv), the QA window drew 434 times without a focus loss or a visible privacy cover. The extra sequences included repeated Add and Back actions, the in-app biometric setup offer, discard, copy, delete, duplicate review and reduced motion. No fingerprint interaction was requested.

The sample test checks for a blank canvas. It cannot detect every visual artifact, system overlay or missed hardware frame. The separate frame timings above use real-time interaction with no pixel sampling.

## Regression checks

The four added local tests cover row sharing across filters, grouped and individual views, search isolation, stable title ordering and replacement of records with the same IDs. All 42 JVM tests passed. The independent reader opened the synthetic backup fixtures and rejected modified tags.

An initial exact search-restoration assertion differed by one physical pixel on three runs at 280 dpi. The check now requires the same row to be visible within one physical pixel of its previous location. The separate tab, category and group checks still require exact offsets. No screen density or device settings were changed.

All 19 device checks on the first signed build’s QA counterpart passed. The [fingerprint revision](../unlock/README.md#fingerprint-handoff-in-152) followed these measurements. Run the checks against isolated QA data with the [acceptance guide](../ACCEPTANCE.md). Use fresh QA storage between scenarios except for each restart test, which follows its setup in a separate process.

| Test class | Passed methods |
| --- | --- |
| BrowsePerformanceTest | browse, glassFrames |
| HomeTest | organizedBrowse, positionsWithinSession, dockAndFavorites |
| DeviceTest | expandedEmptyStates, nativeFormat |
| WindowPrivacyTest | navigationContinuity, addContinuity, confirmationContinuity, interruptedConfirmation, motionAndFeedback, smartGroups, groupsRestart, concurrentUpdate, suspendedReturn |
| FlowTest | discardToPicker, accounts, restart |

The initial candidate also passed six checks before the form transition fix. AcceptanceTest#upgrade verified unchanged vault bytes on first open after replacing the 1.5.1 QA app, restored six synthetic backup entries and reopened an edit. AcceptanceTest#staleOrDamagedVault checked rejected data. WindowPrivacyTest covered quickReturn, windows, linkedAccounts and awayTimeout. The phone suspended background test execution during the 30-second timeout. Bringing the existing QA task forward after the deadline confirmed a locked vault. The test could not establish the exact time of memory release while suspended. Fingerprint authentication was outside this run.

## Original signed installation

Release lint reported zero errors and the existing OldTargetApi warning for target SDK 36. The APK passed checks for application ID, version, permissions, Android backup exclusions, native libraries, alignment and the pinned production certificate. Signing preserved all 169 original package entries.

Both temporary QA packages were removed. The HOT 70 received an in-place update from the revised 1.5.1 (19) to 1.5.2 (20). The installed APK matched the archived file byte for byte. Android retained the app UID, original installation time, data path and both credential-encrypted and device-encrypted directory identifiers. The personal vault stayed closed.

SHA-256 for the original build, archived at `releases/1.5.2-before-biometric-handoff/Priva-1.5.2.apk`, is `279486a8b70642c5089262f2291d1251d2dd7112d7b278d21c0dde14878cdfb8`.
