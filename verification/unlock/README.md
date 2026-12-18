# Unlock and status feedback

## Behavior

- The locked opening screen keeps its shield, title and glass panel under Android’s biometric sheet. No passphrase characters or length are displayed. Choosing **Use passphrase** restores a masked draft. Deliberate cancellation leaves biometric unlock enabled.
- The [Android biometric callback](https://developer.android.com/reference/android/hardware/biometrics/BiometricPrompt) distinguishes user cancellation, lockout and other errors. Temporary failures keep the shortcut. If a damaged shortcut is retired, Priva explains how to enable it again after unlocking.
- Passphrase validation appears under the affected input. Biometric status stays with the sign-in choices. Since 1.5.3, [floating messages](../motion/predictive-back.md#floating-feedback) show warnings and backup details without moving the header. Dismissing one leaves unrelated reminders intact.

## Reproduction

Use the [acceptance variant](../ACCEPTANCE.md) with synthetic credentials. Start each independent test with a clean QA vault. Leave the personal package and device enrollment alone.

1. Run `WindowPrivacyTest#authenticationFeedback` for errors, reset guidance in light and dark themes and toast placement and dismissal.
2. Run `WindowPrivacyTest#biometricCover` without touching the sensor. The open vault must remain covered while enrollment is pending. The test locks the session to cancel.
3. Run `FlowTest#fingerprintSetup` with the device owner present. Authenticate once to enable biometrics in QA.
4. Keep that QA vault. Run `WindowPrivacyTest#unlockPromptCancel` with the English Android prompt. The test selects **Use passphrase** and checks the masked draft.
5. Keep the same vault for `WindowPrivacyTest#fingerprintHandoff` to check the transition, or `WindowPrivacyTest#unlockPromptSuccess` for the shorter functional check. Authenticate once after the app verifies the empty background. The test checks the synthetic records, confirms export still requires fresh verification and locks the vault.

The test renders only the QA activity. The Android prompt and system dimming are outside those images.

## Android 16 verification

On 17–18 December 2026 the isolated 1.4.3 QA build ran on the physical Infinix HOT 70 (X6895). All 32 local tests and 12 distinct device checks passed during this iteration.

- The device owner authenticated for QA setup and unlock. While the real biometric prompt held focus, the test verified that the activity had no native editor, its accessibility subtree was hidden, the privacy shield was absent and the secure window flag remained set. The cancellation test selected **Use passphrase** on the system sheet and verified a masked draft with no warning.
- The remaining tests covered malformed shortcuts, authorization, Autofill isolation, ordinary focus loss, enrollment concealment, return from background, feedback, large text and light and dark themes. Lockout mapping was tested locally without deliberately locking out the phone’s sensor.
- After the fingerprint runs, both feedback tests passed again with the final field error contrast and wording. The light-theme error text measured about 5.3 to 1 against the sampled gray glass background.
- Both QA packages were removed. The official 1.4.2 APK checksum matched the value recorded before testing.

| QA view | Evidence |
|---|---|
| Locked app during Android authentication | [App-owned background](unlock-prompt.png) |
| Shortcut reset | [Light](unlock-reset.png) and [dark](unlock-reset-dark.png) |
| Passphrase validation | [Inline error](passphrase-error.png) |
| Earlier page feedback in 1.4.3 | [Save failure](banner.png) and [large backup notice](notice-large.png) |

## Official update

On 18 December 2026 the production-signed 1.4.3 APK (16) updated 1.4.2 in place on the HOT 70. The certificate matched the existing release. Package checks passed and release lint reported zero errors and 25 warnings. Android retained the app ID, original installation time and both data directory identifiers. Autofill and Credential Manager remained registered. Verification did not open the personal vault.

The installed APK matched the archived release with SHA-256 `374416915edb8180de22b90b9251abf164d1841f73ddbaa61174b8a332a536de`.

## Fingerprint handoff in 1.5.2

18 December 2026, Infinix HOT 70 (X6895), Android 16, user 0. The device owner used an enrolled fingerprint in a disposable acceptance vault. The official vault and Android biometric enrollment were left alone.

The first 1.5.2 build could briefly show the privacy shield after successful authentication. The prompt ended before the encrypted vault finished opening, and the ordinary passphrase form came back under the shield. The revision keeps the empty, noninteractive form in place during the authenticated read. It skips the full-page loading overlay for this particular transition. The regular passphrase path keeps its delayed progress indicator.

[WindowPrivacyTest#fingerprintHandoff](../../app/src/androidTestAcceptance/java/app/priva/vault/WindowPrivacyTest.kt) starts with a synthetic passphrase draft and a synthetic saved account. The test verifies that the prompt removes the native input, hides accessibility descendants and clears the reveal state. A draw listener counts the window state, privacy cover and presence of an editor through the first Home frame. It records no field contents or biometric data.

| App draws observed in one successful unlock per build | Original | Revised |
| --- | ---: | ---: |
| Empty unlock form behind the Android prompt | 4 | 4 |
| Intermediate draw with privacy cover and native editor | 1 | 0 |
| First focused Home draw, no cover | 1 | 1 |

On both runs the test verified the synthetic account and confirmed that unlocking did not authorize export. The original failed the continuity assertion. The revised build passed and locked again. Android controls the system prompt and its dimming. These counts describe the app window and cannot establish how every physical display frame appeared.

All 43 local tests and 21 HOT 70 checks passed on the revision. Cancellation restored a masked draft. The separate setup prompt kept an open vault covered. Checks also covered a damaged shortcut, authorization, protected windows, interruptions, return from background, updates from another session, browsing and restart.

The [navigation test](../performance/README.md#navigation-and-flicker) again found no blank samples across 288 checks on 18 transitions. The [window trace](continuity-1.5.2.csv) recorded 438 draws in 26 sequences without a focus loss or an unexpected cover. These included Add, discard, first copy, delete, duplicate review and reduced motion. The Android fingerprint prompt is measured separately above.

Release lint found zero errors and one existing warning for target SDK 36. After removing both disposable QA packages, the production-signed 1.5.2 (20) replaced the earlier 1.5.2 build in place. The installed APK matched the archive byte for byte. Android retained the app ID, first installation time, data path and both data directory identifiers.

SHA-256 for the revised APK is `f0e44bfec46c369a7032d01ebf7824fe2dc2ce4c86d6118ea151028c672f2f94`.
