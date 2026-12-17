# Unlock and status feedback

## Behavior

- The locked opening screen keeps its shield, title and glass panel under Android’s biometric sheet. No passphrase characters or length are displayed. Choosing **Use passphrase** restores a masked draft. Deliberate cancellation leaves biometric unlock enabled.
- The [Android biometric callback](https://developer.android.com/reference/android/hardware/biometrics/BiometricPrompt) distinguishes user cancellation, lockout and other errors. Temporary failures keep the shortcut. If a damaged shortcut is retired, Priva explains how to enable it again after unlocking.
- Passphrase validation appears under the affected input. Biometric status stays with the sign-in choices. A shared banner keeps recovery steps and backup details available until dismissal. Routine successes use brief in-app snackbars. Dismissing a banner leaves unrelated reminders intact.

## Reproduction

Use the [acceptance variant](../ACCEPTANCE.md) with synthetic credentials. Start each independent test with a clean QA vault. Leave the personal package and device enrollment alone.

1. Run `WindowPrivacyTest#authenticationFeedback` for errors, reset guidance in light and dark themes and banner dismissal.
2. Run `WindowPrivacyTest#biometricCover` without touching the sensor. The open vault must remain covered while enrollment is pending. The test locks the session to cancel.
3. Run `FlowTest#fingerprintSetup` with the device owner present. Authenticate once to enable biometrics in QA.
4. Keep that QA vault. Run `WindowPrivacyTest#unlockPromptCancel` with the English Android prompt. The test selects **Use passphrase** and checks the masked draft.
5. Keep the same vault for `WindowPrivacyTest#unlockPromptSuccess`. Authenticate once after the app verifies the empty background. The test checks the synthetic records, confirms export still requires fresh verification and locks the vault.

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
| Shared page feedback | [Save failure](banner.png) and [large backup notice](notice-large.png) |

## Official update

On 18 December 2026 the production-signed 1.4.3 APK (16) updated 1.4.2 in place on the HOT 70. The certificate matched the existing release. Package checks passed and release lint reported zero errors and 25 warnings. Android retained the app ID, original installation time and both data directory identifiers. Autofill and Credential Manager remained registered. Verification did not open the personal vault.

The installed APK matched the archived release with SHA-256 `374416915edb8180de22b90b9251abf164d1841f73ddbaa61174b8a332a536de`.
