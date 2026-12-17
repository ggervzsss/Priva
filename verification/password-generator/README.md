# Priva · Password generation and app switching

## Use the standalone generator

Starting in 1.4.1, unlock Priva and tap the key on the Home bar, or open **+ → Password generator**. You can use the utility even if your vault contains no accounts.

- A fresh password is ready when the page opens. Change its length or character switches to generate another one. The circular arrow regenerates with the same settings.
- The password starts hidden. In 1.4.2, tap the eye to see each new password as you adjust the settings or refresh. Tap again to hide it. Leaving the screen, switching apps or locking Priva hides it too.
- Tap **Copy password** to copy even when the password is hidden. The first-copy warning hides any visible password. Later copies leave the eye as you set it. **Copied** confirms that Priva handed the password to Android. Paste it only into a trusted destination. Android or your keyboard may retain clipboard contents.
- Back closes the generator. Priva stores only your length and character choices in local preferences. It creates no vault entry or password history. Keep a separate copy somewhere safe if you need the password again.

If you want to save the password in Priva, copy it before opening the account editor. Select **Password**, paste into the password field and save. Changing a password in Priva does not change it on the service. Generation is available only from Home and the **+** menu.

Choose 16–64 characters and any nonempty combination of uppercase, lowercase, numbers and symbols. Every selected type appears at least once. The available symbols are `!@#$%&*+-=?_`.

[CISA recommends at least 16 characters](https://www.cisa.gov/sites/default/files/2025-09/Poster2_Practice_These_Four_Essentials_CAMToolkit2025_508.pdf) and unique, random passwords. [NIST SP 800-63B-4 §3.1.1.2](https://pages.nist.gov/800-63-4/sp800-63b.html#passwordver) sets a 15-character minimum for verifiers using a password as the only factor. It supports password managers and discourages verifier composition rules. Priva chooses 20 as a default with extra margin. These options govern generation only. Manually entered credentials retain their existing validation.

### Android 16 checks for 1.4.2

All 30 local tests and 12 Android 16 checks passed. The HOT 70 ran the device checks in the isolated QA app with synthetic data.

- A developer value stayed visible past the previous ten-second limit. Tapping the eye hid it. Revealing a second passphrase hid the first.
- The generator kept the chosen visibility through refresh, slider changes, character switches and repeat copying with an in-memory clipboard. The first-copy confirmation hid the value.
- Navigation, a quick app switch and locking cleared visibility. Two inactivity runs lost focus and timed out. With the QA app in the foreground, the 30-second inactivity lock cleared the revealed password and returned to the unlock screen.
- The signed 1.4.2 update kept the existing 1.4.1 application ID, data directory identifiers and original installation time. The installed APK matched the signed archive. Verification did not open the personal vault.

### Android 16 checks for 1.4.1

All 30 local checks and 11 Android 16 checks passed. These views use synthetic data from the isolated QA app on the Infinix HOT 70.

| Home | Add menu | Generator |
| --- | --- | --- |
| ![Home with key shortcut](standalone/light.png) | ![Named generator option](standalone/utility-menu.png) | ![Copy password dock](standalone/generator.png) |

| Saved preferences | New account | Edit account |
| --- | --- | --- |
| ![Dark generator with custom settings](standalone/generator-dark.png) | ![New account without generator](standalone/new-account.png) | ![Edit without generator](standalone/edit-account.png) |

- `WindowPrivacyTest.standaloneGenerator` exercises both entry points with an empty vault, masking, refresh, clipboard cancellation, saved settings after locking, and the new-account form.
- `HomeTest.generatorCopy` uses an in-memory clipboard substitute. It verifies first-copy approval, character constraints, a new value on refresh, no vault changes and blocked copying after lock. The phone’s system clipboard and external paste were not exercised.
- `WindowPrivacyTest.passwordEditor` checks that the shortcut is absent and an existing password survives a nickname edit and unlock.
- `HomeTest.loadingAndLargeGenerator` checks the standalone action at 200% text with reduced motion and solid surfaces.

## Switch apps

**Settings → Security → Lock after inactivity** offers 30 seconds, 2 minutes (default) and 5 minutes. Time in other apps counts. For example, after one minute idle in Priva, a five-minute timeout leaves four minutes away. Passwords are concealed when Priva loses focus. Use **Lock now** before sharing an unlocked device. [Security notes](../SECURITY.md#switching-apps) describe immediate lock cases and memory limitations.

## Loading audit

The original app had two indeterminate linear indicators and no circular spinners.

| Surface | Result |
| --- | --- |
| Link an app | Keep search accessible while the installed-app query runs. Show fixed icon and text silhouettes until results, error or empty state. |
| Vault unlock, provider unlock, opening a backup | Use a fixed set of rows independent of account count and contents. Delay visible feedback 180 ms to avoid flashing during fast operations. |
| Creating a vault, verifying identity, changing a passphrase, save, delete, import and export | Keep the form in place, block repeated actions immediately and show the task name for longer operations. |
| Android biometric prompt and sensitive refresh | Keep the opaque privacy cover. Android owns its prompt. |
| Home, groups, service picker, linked accounts, search, detail and preferences | Local data is available immediately. Keep existing icon fallbacks and signature warnings. |

Reduce motion keeps placeholders static. The animated state changes opacity on a single layer. No password, package identifier or account count determines placeholder dimensions.

## Historical verification for 1.4.0

The following captures and tests document the original editor implementation. Version 1.4.1 moved generation out of the account form.

The HOT 70 (Infinix X6895, API 36) ran the separate acceptance build with synthetic data. The images below are renders of that protected QA window. The loading examples use the actual composables with an intentionally held loading state. Light and dark modes use the existing glass surfaces. The large text example uses 200% text, solid surfaces and reduced motion.

| Editor | Create | Replace |
| --- | --- | --- |
| ![Generate password below the password field](generate-entry.png) | ![Light generator](generate.png) | ![Dark generator](generate-dark.png) |

| Installed apps | Reduced motion unlock | Security | Large text |
| --- | --- | --- | --- |
| ![App list placeholders](skeleton.png) | ![Static placeholders](still.png) | ![Inactivity options](inactivity.png) | ![Scrollable generator](generator-large.png) |

### Reproduction

Use the isolated acceptance package from the [acceptance guide](../ACCEPTANCE.md). Clear only its disposable data before each of these tests.

- `WindowPrivacyTest.generatePassword` covers default length, temporary reveal, refresh, cancelling the first-copy warning without touching the clipboard, digits only, disabling the last switch, draft acceptance, cancellation of a replacement, explicit save and reopening the encrypted vault.
- `HomeTest.loadingAndLargeGenerator` renders the pulse and still states and verifies that the action is scrollable into view at 200% text.
- `WindowPrivacyTest.quickReturn` selects five minutes, checks concealment on stop, retains an unsaved nickname, remasks the password, drops a pending deletion and revokes export approval.
- `WindowPrivacyTest.suspendedReturn` moves the QA session’s last-input timestamp to simulate four and five minutes of inactivity without advancing the phone clock. This exercises the foreground deadline check independently of timer execution.
- `WindowPrivacyTest.awayTimeout` spends 31 seconds in the stopped state with a 30-second limit and reauthenticates on return.
- `WindowPrivacyTest.concurrentUpdate` writes through a second authenticated repository while the first activity is stopped and checks the new account group after resume.

The local `PasswordGeneratorTest` covers all 735 allowed length and type combinations plus invalid bounds and empty selections. This verifies output constraints. The security of the randomness relies on Android’s cryptographic generator.

### Results

All 29 local tests and 27 distinct Android 16 checks passed. The physical device suspended the background test runner during the real 30-second timeout case. Bringing the same task forward after about one minute allowed the runner to finish. Priva required authentication before displaying the vault. The four- and five-minute cases used a simulated last-input time. Neither test establishes that Android runs a background callback at an exact instant.

Additional coverage included account and developer workflows, relaunch, a second unlock, grouped and linked accounts, the app picker, stale and damaged storage, interrupted dialogs, foreground expiry, fresh approval and synthetic browser and provider requests. The generator workflow and large text checks passed again after increasing the space between adjacent controls. The test did not change the phone's password providers, use a real vault or repeat live Chrome or fingerprint verification.
