# Priva 1.4.0 · Password generation and app switching

## Create or replace a password

1. Add or edit an account, select **Password** and tap **Generate password**.
2. Keep the 20-character default or choose 16–64 characters. Adjust uppercase, lowercase, numbers and symbols to suit the site. At least one type must stay on. Every enabled type appears at least once. A symbol comes from `!@#$%&*+-=?_`.
3. The eye reveals the candidate temporarily. Refresh generates another password. Copy uses the existing sensitive clipboard path and first-copy warning. Copying leaves the draft unchanged.
4. Tap **Use password** or **Replace in editor**. Back leaves the original draft alone. **Save** or **Save changes** writes the account to the local encrypted vault.

Only the service can change the actual login. Keep access to the old credential until the service confirms the change. Unsaved drafts can be lost on lock, process death or a conflicting save through Android's password provider. The generator is for service passwords. Keep vault and backup passphrases independently recoverable.

[CISA recommends at least 16 characters](https://www.cisa.gov/sites/default/files/2025-09/Poster2_Practice_These_Four_Essentials_CAMToolkit2025_508.pdf) and unique, random passwords. [NIST SP 800-63B-4 §3.1.1.2](https://pages.nist.gov/800-63-4/sp800-63b.html#passwordver) sets a 15-character minimum for verifiers using a password as the only factor. It supports password managers and discourages verifier composition rules. Priva chooses 20 as a default with extra margin. These options govern generation only. Manually entered credentials retain their existing validation.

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

## Android 16 verification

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
