# Priva 1.0.4 · Confirmation dialogs

## What flashed

Version 1.0.3 moved the Add sheet into the activity window. Five other confirmations still used separate alert windows. When focus left the activity, Priva covered it before the alert gained focus. Dismissal could create a second gap. A single dialog could therefore look like it had opened twice.

The [confirmation host](../../app/src/main/java/app/priva/vault/ConfirmationDialog.kt) now draws above navigation in the existing secure activity. It uses the same dim layer as Add. Focus, Back, touch and accessibility traversal stay with the dialog. A copy warning remasks a revealed value before opening. The session discards confirmation requests on lock. Only the explicit secondary button on the duplicate dialog opens the existing item.

The activity still covers the entire interface immediately on external focus loss or pause. Android owns biometric authentication and the document picker. The biometric setup offer is part of Priva. The actual system prompt uses an opaque shield while authentication is pending, including any changes in focus. No delay was added to the privacy checks.

## Regression measurements

The same physical Infinix HOT 70 (X6895, Android 16) ran disposable QA builds from the 1.0.3 and 1.0.4 app sources. [WindowTrace](../../app/src/androidTestAcceptance/java/app/priva/vault/WindowTrace.kt) counts window focus losses and activity draws with the shield visible. A draw is a rendering event, so several covered draws can form one visible flash. Draw totals vary with scheduling and animation duration.

| Scenario | 1.0.3 focus losses | 1.0.3 covered / total draws | 1.0.4 focus losses | 1.0.4 covered / total draws |
| --- | ---: | ---: | ---: | ---: |
| [Biometric setup offer](offer.png) | 1 | 3 / 8 | 0 | 0 / 4 |
| [Discard edits](discard.png), keep editing then discard | 2 | 9 / 24 | 0 | 0 / 16 |
| [First copy](copy.png), reveal then cancel twice | 2 | 8 / 36 | 0 | 0 / 34 |
| [Delete](delete.png), cancel twice | 2 | 12 / 30 | 0 | 0 / 18 |
| Similar item, review existing | 1 | 5 / 14 | 0 | 0 / 10 |
| **Total** | **8** | **37 / 112** | **0** | **0 / 82** |

Additional 1.0.4 tests measured zero focus losses and zero covered draws during duplicate dismissal by Back and outside tap (41 draws) and during [dark, solid, reduced-motion deletion](reduceddelete.png) with Back (10 draws). Four Add and Back cycles also recorded zero focus losses and zero covered draws out of 37. A lock while deletion was pending preserved the record and removed the dialog. The Android biometric test selected Enable, verified concealment and cancelled by locking. It did not complete fingerprint authentication.

## Reproduction

Build the [acceptance variant](../ACCEPTANCE.md) and use only its disposable package and synthetic records. Run [WindowPrivacyTest](../../app/src/androidTestAcceptance/java/app/priva/vault/WindowPrivacyTest.kt) methods separately with clean QA data. The duplicate checks run in [FlowTest.accounts](../../app/src/androidTestAcceptance/java/app/priva/vault/FlowTest.kt). Keep its QA data for FlowTest.restart. All images here are renders of synthetic QA views. Screenshot restrictions remain enabled.

## Keyboard and navigation

A separate touch run on the QA app reproduced a keyboard positioning problem. After editing a native password field, tapping the app’s Back arrow left the soft keyboard visible behind the discard question. The modal opening code now explicitly hides the keyboard. The confirmation panel and Add sheet use the screen’s system bars and cutout as their boundaries, so their position is independent of the keyboard animation.

Retest with a disposable account and a software keyboard.

1. Open the account, tap Edit, focus the password input and type a character. Confirm the keyboard is visible.
2. Tap the top Back arrow. Verify the discard panel is visible and the keyboard is gone.
3. Choose Keep editing, tap Back again, then discard. Open Delete account and cancel with Android Back. Verify the record still exists.
4. Return home, focus Search, tap + with the keyboard open, then dismiss with Android Back.

Both keyboard checks passed on the HOT 70. The activity retained window focus through this sequence. No copy was accepted and no real passwords were inspected.

## Build results · 16 December 2026

All 11 JVM tests and 11 Android 16 device tests passed. The run covered confirmation continuity, window privacy, interrupted deletion, biometric cancellation, Add, motion and feedback, account editing, restart, developer secrets, Back and themes, and Home. No Android 13 tests ran for this change.

The signed 1.0.4 APK (version code 8) matched the pinned production certificate, all 444 original payload entries and the service icon inventory. Release lint reported zero errors and ten warnings. The disposable packages were removed. The installed production APK remained at 1.0.3.

APK SHA-256 `4a9e93b30073b1cbb72cb79382b16a5625695f4ae29ad167e1c96c153400efad`
