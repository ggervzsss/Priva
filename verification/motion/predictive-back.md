# Priva 1.5.3 — Navigation & Motion Refinements

18 December 2026, build 21, target SDK 36. All device checks used an Infinix HOT 70 (X6895) running Android 16, user 0, with synthetic data in Priva QA.

## What changed

In 1.5.2, the toolbar and Android Back key used Priva’s slide and fade. Edge swipes used the default predictive transition, which scaled the page toward its center. The existing navigation test clicked the toolbar button and missed that difference.

[VaultNavigation](../../app/src/main/java/app/priva/vault/MainActivity.kt) now supplies both predictive transitions to the existing NavHost. [PageMotion](../../app/src/main/java/app/priva/vault/Motion.kt) mirrors the horizontal axis for swipes from the opposite edge. The previous page enters from 32 dp away as the current page moves up to 16 dp and fades out. The glass background stays in place. Android continues to handle gesture progress, commit and cancellation. Reduce motion disables both page transitions. Back from the root of the app remains under Android’s control.

## Returning to Home in the first build

The [measurements](back-gestures.csv) cover Settings, Password Generator and a synthetic account detail. For each page the test tapped Back, sent the Android Back key and injected touchscreen swipes from the left and right edges. It reopened the page before each input and checked for Search vault after every return.

| Input | 1.5.2 minimum scale | 1.5.3 minimum scale | Maximum vertical shift in 1.5.3 |
| --- | ---: | ---: | ---: |
| Toolbar Back | 100% | 100% | 0 px |
| Android Back key | 100% | 100% | 0 px |
| Left edge | 70% | 100% | 0 px |
| Right edge | 70% | 100% | 0 px |

A temporary QA draw listener measured the outgoing toolbar button relative to its resting position. Its top previously moved down by 223 px on both edge swipes. In 1.5.3 the button stayed level and moved horizontally in the swipe direction. All 217 sampled draws kept the privacy cover hidden. The 1.5.2 scale estimate used the button width. The 1.5.3 check used height because the left screen boundary can clip the button width when the page slides left. These measurements cover uniform scaling in Priva’s window. They do not measure every hardware frame or Android’s gesture indicator.

## Regression test

Run [WindowPrivacyTest#predictiveBack](../../app/src/androidTestAcceptance/java/app/priva/vault/WindowPrivacyTest.kt) using the [isolated acceptance package](../ACCEPTANCE.md) with fresh QA storage. The test sends progress through AndroidX for both edges at 18%, 40% and 20%. It checks scale, vertical position, direction, reversal, cancellation, window security and the privacy cover. It repeats in dark mode with Reduce motion enabled. The separate navigation continuity test checks 16 samples on each of 18 transitions, including service groups, the editor and the discard dialog.

The new test also completed a fresh gesture after both cancellations in each motion mode. All 43 local tests passed. The HOT 70 passed the input comparison, the predictive Back test and ten regression checks. The 288 navigation samples showed no blank content. Other checks covered Add, confirmation and interruption handling, discarding drafts, action feedback, service groups, returning from the background, secure windows and list positions.

## Original signed installation

Release lint reported zero errors and the existing OldTargetApi warning for target SDK 36. The APK passed the package, permission, backup exclusion, native library and production certificate checks. After removal of the two QA packages, the HOT 70 received an in-place update from 1.5.2 (20) to 1.5.3 (21). The installed APK matched the signed archive byte for byte. Android retained the application UID, first install time, data path and both data directory identifiers. The personal vault stayed closed.

SHA-256 for `releases/1.5.3-before-toasts/Priva-1.5.3.apk` is `e8e6e9b26fbed1a6c91e65b3015e7cce866c704b0915d501e5eda11827d73696`.

## Floating feedback

The revised 1.5.3 uses one bottom overlay in [ScreenFrame](../../app/src/main/java/app/priva/vault/MainActivity.kt). Both the vault and the locked screens use it, as does the separate password request window. [Feedback.kt](../../app/src/main/java/app/priva/vault/Feedback.kt) keeps the content in the secure activity. It sends no message to a system toast service. Warnings take precedence over brief confirmations and backup notices. A dismiss action checks the current message before clearing it.

| Feedback | Behavior |
| --- | --- |
| Saved, deleted, favorite or security setting changed | 3.5 seconds |
| Page error | 8 seconds, with a close button |
| Import, restore and export details | 12 seconds, with a close button |
| Delayed progress message | Until the operation ends, after a 180 ms delay |
| Field issue or biometric fallback | Inline beside the input or sign-in option |
| Copy approval or destructive decision | Confirmation dialog |

Android accessibility preferences can extend the timeouts. The text can scroll independently at large sizes. The host respects safe insets, reserves space for the dock and hides under modal decisions. The existing full-screen loading states for vault opening and backup inspection remain unchanged.

[Save confirmation](toast-saved.png), [warning on Home](toast-warning.png) and [backup notice with doubled text](toast-large.png) are app-owned renders from the disposable QA package. The large text fixture supplies a synthetic notice to the screen to exercise wrapping. Locking a real session clears its messages.

### Failed passphrase change

On the HOT 70, the first build moved the toolbar up by 140 px when its Back button removed a warning above the header. Swiping instead kept the warning visible on Security, Settings and Home. In the revision the overlay has no effect on page height. A committed navigation change clears page errors, while cancelling a preview keeps the error with its form.

| Back input | Original toolbar shift | Revised toolbar shift | Screens with stale warning before → after |
| --- | ---: | ---: | ---: |
| Toolbar | 140 px | 0 px | 0 → 0 |
| Left edge | 0 px | 0 px | 3 → 0 |
| Right edge | 0 px | 0 px | 3 → 0 |

The test used an incorrect current passphrase in the synthetic vault and checked the warning at each destination. [WindowPrivacyTest](../../app/src/androidTestAcceptance/java/app/priva/vault/WindowPrivacyTest.kt) now checks header geometry, dismissal and Back cancellation in `authenticationFeedback` and `pageToastNavigation`.

### Other Back paths

The first build intercepted Back in the editor and licenses list even when there was no local step to close. A right-edge swipe then moved the page to the right like the toolbar button. [Editor](../../app/src/main/java/app/priva/vault/Editor.kt) now intercepts Back only for nested choices and unsaved changes. [Licenses](../../app/src/main/java/app/priva/vault/Settings.kt) only intercepts it when a license is open. An untouched editor, the initial service picker and the licenses list can preview the previous page.

- **Settings and security.** Both edges and the toolbar left the same screen after viewing Autofill, Appearance, Backup, About, Security and the license list. Leaving export cleared its temporary verification. A wrong passphrase stayed with the export form. The biometric setup check stopped at the form, before a fingerprint prompt.
- **Accounts and secrets.** Returning from group creation, editing a member, and viewing or editing a developer secret kept the expected parent. A right-edge swipe moved the page left on each of those paths.
- **Keyboard.** When the service search keyboard was open, either edge hid the keyboard first and kept the picker. A second swipe left it. The toolbar button exited the picker in one step. This distinction preserves Android keyboard dismissal.
- **Linked accounts and drafts.** Both edges and the toolbar returned from the provider or linked service to the referring record. Back closed the sign-in menu and nested choosers locally. An unsaved draft still required a discard decision. Cancelling kept the draft.
- **Dialogs and overlays.** Left and right swipes dismissed the current category chooser, Add sheet, copy, delete, duplicate or discard dialog without navigating away from the underlying screen. One run stopped before an Add swipe at the focus, privacy cover and lock precondition. The test did not identify which condition failed. A fresh run passed the entire sequence with that check unchanged.
- **Locked screens.** The create, restore and unlock help screens returned to their expected parent. No personal backup was opened. No fingerprint or enrollment change was needed.

The [revised build measurements](back-paths.csv) record 125 Back actions across 44 scenarios. These used toolbar taps and injected touchscreen gestures from both physical edges. In the 93 actions with measurable toolbar draws, all 1,590 samples kept the original toolbar height, zero vertical displacement and no privacy cover. Empty geometry cells represent checks of state and destination only. Horizontal offsets describe the visible toolbar button. On the HOT 70 its left edge is clipped after 14 px of leftward motion.

A separate right-edge preview check confirmed that Settings, licenses, the picker, details and a clean editor moved left. A new draft or modified editor stayed put for the discard decision. The navigation continuity check passed all 288 samples. Other checks covered normal and reduced motion, confirmation interruption, quick return, message replacement, automatic dismissal, dark theme and doubled text size.

## Revised signed installation

On 18 December 2026 the HOT 70 received the revised production-signed 1.5.3 (21) in place after QA removal. The installed APK matched the new archive byte for byte. The signing certificate, application UID, first install time, data path and both data directory identifiers were unchanged. The personal vault stayed closed.

The release passed the package, permission, backup exclusion and native library checks. Release lint reported zero errors and one existing OldTargetApi warning for retaining target SDK 36.

SHA-256 for `releases/1.5.3/Priva-1.5.3.apk` is `172db18b6e4c888bc934e44136e313cf08f7860fffa3c399ae2759dad41a7033`.
