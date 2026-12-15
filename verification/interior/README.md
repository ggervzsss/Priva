# Priva 1.0.2 · Windows and appearance

The previous build covered the activity when any window took focus. This included Priva's own dialogs and sheets. The system's screenshot restriction and the opaque in-app privacy cover serve different purposes.

The updated [window handling](../../app/src/main/java/app/priva/vault/WindowPrivacy.kt) registers the root of a Priva dialog or sheet only for its lifetime. The underlying [activity](../../app/src/main/java/app/priva/vault/MainActivity.kt) can show a masked frame while a registered window holds focus, the activity is resumed, the device is unlocked and the rendered session matches the current session. It remasks revealed values. Losing focus to a different window hides both the activity and the dialog. The system biometric prompt gets a non-sensitive shield backdrop. Android controls its own prompt and any additional dimming.

A static frosted canvas, reflective controls and raised opaque panels extend the home screen to sign-in, editing, item details, Settings and backup. The Add sheet draws a single dim layer. Alert dialogs use Android's dim layer. Solid surfaces and Reduce motion remain available under Settings → Appearance.

## Reproduction

Use [the disposable acceptance variant](../ACCEPTANCE.md) on a test phone. Build with `./gradlew -PprivaAcceptance :app:assembleAcceptance :app:assembleAcceptanceAndroidTest :app:testAcceptanceUnitTest`. Install only the two acceptance APKs for instrumentation. Start each test with an empty QA installation except for the accounts → restart sequence.

- [WindowPrivacyTest](../../app/src/androidTestAcceptance/java/app/priva/vault/WindowPrivacyTest.kt) exercises the production activity and inspects its actual cover, registered windows and secure flags. The windows test checks the Add sheet, copy and deletion prompts, unsaved changes, large choices in reduced motion, an unregistered test window and leaving the foreground with a modal open.
- The biometricCover test opens an Android prompt in a synthetic vault and cancels it by locking. It checks concealment, cancellation and recovery without requiring an authentication attempt or modifying device enrollment.
- The pictures are QA renders of app-owned views only. A regular dialog's system dim layer and Android's biometric window are outside the captured views. Priva's own bottom sheet scrim is included. The application never records a live vault to create glass.

## Device views

| Device | Sample views |
|---|---|
| Infinix X670, Android 13 | [Welcome](13-ui-welcome.png) · [Add](13-ui-add.png) · [Settings](13-ui-settings.png) · [Dark theme](13-ui-dark.png) |
| Infinix HOT 70, Android 16 | [Add](16-ui-add.png) · [Reduced motion](16-ui-reduced.png) · [Settings](16-ui-settings.png) · [Security](16-ui-security.png) · [Backup](16-ui-backup.png) |
| HOT 70, access | [Welcome](16-ui-welcome.png) · [Unlock](16-ui-locked.png) · [App backdrop during biometric prompt](16-ui-biometric.png) |
| HOT 70, accounts | [New account](16-ui-editor.png) · [Details](16-ui-detail.png) |

## Results on 16 December 2026

Priva QA 1.0.2 (6) on two physical phones. Times are seconds per complete instrumentation method. All seven methods finished successfully on each device.

| Method | Android 13 | Android 16 |
|---|---:|---:|
| WindowPrivacyTest#windows | 25.976 | 16.674 |
| WindowPrivacyTest#biometricCover | 3.304 | 3.419 |
| FlowTest#accounts | 28.842 | 29.933 |
| FlowTest#restart | 4.087 | 4.452 |
| FlowTest#developers | 37.891 | 38.892 |
| FlowTest#backAndTheme | 37.702 | 38.357 |
| HomeTest | 19.814 | 16.253 |

On the first final Android 13 backAndTheme run the QA activity lost focus and stopped. The runner observed the vault had locked but could not find an active Compose hierarchy for the unlock-screen assertion. The same test passed on retry with no code or timeout changes. The biometric test covered the Android prompt and automatic cancellation only. The user did not have to authenticate.

All 11 JVM tests passed. In the final light-theme renders the welcome footer contrast measured 4.72:1 on both phones.

## Release artifact

The signed APK uses the existing production identity and version code 6. Release lint reported zero errors and ten existing warnings. Package checks verified the signature, permission allowlist, backup exclusions, native alignment and all 444 original payload entries. The 47 vector resources and notices are present.

APK SHA-256 7c88160a482eb867e61f33047df074432353879800a1bbde2bc3855f27fce538

Only the isolated acceptance build ran on the phones. The release APK was archived locally without installation. Both QA packages were removed on each device. The HOT 70 retained the original 1.0.1 checksum.
