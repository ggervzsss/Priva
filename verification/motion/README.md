# Priva 1.0.3 · Motion and feedback

## Add sheet

On 16 December 2026 the installed production 1.0.2 APK on the Infinix HOT 70 (X6895, Android 16) matched the archived SHA-256. After the owner unlocked it, one tap on + produced one new focused window. Android reported focus leaving the activity at 02:39:58.313 and entering the sheet at 02:39:58.328. No screenshots, vault records or screen hierarchy were collected from the production app. The measurement shows a handoff gap. It cannot show individual secure pixels.

[WindowPrivacyTest.addContinuity](../../app/src/androidTestAcceptance/java/app/priva/vault/WindowPrivacyTest.kt) measured the activity on the same phone with disposable data. It attached an Android draw observer and a window focus listener before four Add and Back cycles.

| App code | Focus losses | Activity draws with the privacy cover visible |
| --- | ---: | ---: |
| 1.0.2 | 4 | 20 of 47 |
| 1.0.3 | 0 | 0 |

The old secure sheet occupied another window. Losing focus correctly activated the opaque cover until Priva could establish that its sheet had focus. The [new sheet](../../app/src/main/java/app/priva/vault/AddSheet.kt) uses the secure activity window. No delay or exception was added to concealment. The modal blocks background controls and accessibility traversal. Back, dismissal outside the sheet and dragging down all work. The handle stays available when a short viewport requires scrolling.

[Light sheet](motionsheet.png) · [Dark sheet with Reduce motion](stillsheet.png)

## Navigation

[Page motion](../../app/src/main/java/app/priva/vault/Motion.kt) follows the [Material shared axis pattern](https://github.com/material-components/material-components-android/blob/master/docs/theming/Motion.md#shared-axis) with separate [forward and pop transitions](https://developer.android.com/develop/ui/compose/system/predictive-back-setup). Content moves up to 32 dp across a stationary glass background. Forward and back reverse direction, including in RTL. Entry takes 230 ms and exit takes 165 ms. Local form steps dispose the old inputs before animating the next step. The lock boundary immediately replaces the composition.

[Forward sample](motionforward.png) · [Back sample](motionreturn.png)

The images show intermediate states of synthetic QA screens. With Reduce motion enabled, the forward sample at 96 ms matched the settled Settings image byte for byte. The return sample at 112 ms matched Home. These times refer to the Compose test clock.

## Feedback

[Android recommends snackbars for foreground feedback](https://developer.android.com/guide/topics/ui/notifiers/toasts). The [in-app toast host](../../app/src/main/java/app/priva/vault/Feedback.kt) presents one fixed confirmation at a time inside the secure window. It uses a polite accessibility announcement and the accessibility-adjusted timeout. New confirmations replace old ones. Lock discards them. No record name or field value is interpolated.

| Outcome | Feedback |
| --- | --- |
| Create, edit, delete, star or unstar | Brief confirmation after a successful write |
| Biometric setting or passphrase changed | Brief confirmation. The existing backup passphrase rule remains on the relevant screens |
| Copy | [Android's built-in confirmation](https://developer.android.com/develop/ui/views/touch-and-input/copy-paste) only |
| Invalid input | [Field-level guidance](https://developer.android.com/develop/ui/compose/quick-guides/content/validate-input) |
| Failed action, import result, export receipt or backup reminder | Persistent feedback with recovery steps, details or actions |
| Destructive or ambiguous decision | Explicit confirmation dialog |

[Favorite confirmation](favorite.png) · [Deletion above the dock](deleted.png)

## Verification on Android 16

All 11 JVM tests passed. All nine device tests ran against a disposable QA install on the HOT 70. The tests used synthetic values. No Android 13 tests ran for this change.

| Tests | Coverage |
| --- | --- |
| WindowPrivacyTest · addContinuity, windows, biometricCover | Four Add and Back cycles, dialogs, unrelated windows, concealment, locking, system prompt cancellation |
| WindowPrivacyTest · motionAndFeedback | Forward and return views, reduced motion, sheet dismissal by tap and swipe, feedback replacement and expiry, position above the dock, lock cleanup |
| FlowTest · accounts, restart, developers, backAndTheme | Add, edit, duplicate, delete, restart, draft privacy, reveal timeout, predictive Back cancellation, idle lock |
| HomeTest · dockAndFavorites | Filtering, services, dock position, larger type, themes |

The production APK has version code 7. Signature validation matched the pinned production certificate. All 444 original payload entries matched and 47 service vectors were present. Release lint reported zero errors and ten warnings.

APK SHA-256 `88b1d94fd5194812b071e626957638d762f7a1cbd9e95aed5e6e65e4c786ca51`

## Frame timing

The initial debuggable QA run showed 3 missed deadlines across 882 reported frames for Add and 10 across 302 for Settings. For a closer comparison the test used optimized 1.0.2 and 1.0.3 bytecode in separate runs with the same synthetic vault. Each disposable APK used the QA package, its own provider and permission names, the QA label, test version metadata and a local debug signature. All payload entries apart from the manifest and signing metadata matched the corresponding build. Both packages received the same ART speed compilation.

Each sequence warmed up once, reset the QA package's Android graphics statistics, then repeated five open and Back cycles with touch and system Back events. Android's frame counts include animations. A transition that draws more frames can lower the percentage of late frames without reducing the number of missed deadlines. These short observations describe one phone and workload.

| Optimized code | Missed deadlines / frames | Median | 95th percentile | 99th percentile |
| --- | ---: | ---: | ---: | ---: |
| Add · 1.0.2 | 8 / 1,685 | 10 ms | 15 ms | 38 ms |
| Add · 1.0.3 | 1 / 938 | 15 ms | 16 ms | 18 ms |
| Settings · 1.0.2 | 10 / 80 | 14 ms | 32 ms | 44 ms |
| Settings · 1.0.3 | 10 / 408 | 10 ms | 26 ms | 38 ms |

Add showed fewer missed deadlines and a shorter long tail. Its median increased by 5 ms. Settings showed the same absolute number of missed deadlines, with a lower median and 95th percentile. Both QA packages were removed after testing. The production install remained at 1.0.2 with its original APK checksum.
