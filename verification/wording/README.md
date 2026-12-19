# Priva 1.6.1 — Clearer wording and Cloudinary

Android build 24, 19 December 2026. The [writing guide](../../DESIGN.md#interface-wording) defines the terms used in the interface.

## How to read a saved account

If you use Google to sign in to GitHub, edit GitHub and choose **Sign-in details → Another account**. Choose your Google account. On GitHub, **Sign-in account** identifies the account you chose. On Google, **Linked services** lists GitHub. If Render uses GitHub, Render shows a **Sign-in chain**. Priva records these links locally. It has no information about whether you are currently signed in.

Choose **Email or username only** to remember an account without storing a password. The service may still require a password. Choosing this option for an account with a saved password removes that password from Priva and unlinks its Autofill app when you confirm the change.

## Audit coverage

The review covered Priva-owned text in the Android manifest, resources, Compose screens, native input fields, system prompt configuration and messages produced by the vault and backup code. It included icon descriptions, loading states and text created from counts or account details. Service names, search aliases, Android-owned controls, license texts and user data retain their original wording.

| Area | What the wording explains |
| --- | --- |
| Welcome, unlock and Security | Which passphrase to enter, how to retry, when biometric unlock is available and how time away counts toward locking |
| Home, search, Favorites and groups | Whether the vault is empty, a filter has no items or a search has no matches. Service headings match the picker |
| Add sheet and account editor | Which sign-in details will be saved, how to use an existing account, when a new sign-in account is saved and what a nickname means |
| Account details, links and dialogs | Which service uses which account, what changes in Priva and why a linked account cannot be deleted yet |
| Developer secrets and generator | Variable naming and size limits, what deletion removes, which settings persist and when to copy a generated password |
| Autofill and password requests | Which apps and websites are eligible, when to verify and where the updated password is saved |
| Backups | Whether an export has been recorded, how to restore on another phone, which items will change and how many changed after import |
| Settings, help and feedback | Current control names, clipboard and device limits, recovery actions, and the distinction between a vault passphrase and a backup passphrase |

## Compatibility

The backup screen reads the same format selection as the file writer. Existing files keep their original format. With nested sign-in links the minimum reader is 1.6.0, even when an Android app is also linked. Without a chain, an app link requires 1.3.0. Other linked accounts, accounts without saved passwords, websites and notes require 1.1.0. Basic items keep the original format.

## Screens from the NOTE 12

The QA tests drew these views from the secure app window using sample data. The password update view uses a synthetic request. The screenshots contain no personal vault data.

- [Sign-in choices](sign-in-details.png) and [a saved account with a linked service](sign-in-account.png)
- [An import conflict where replacing an account would remove a password](review-backup.png)
- [Updating the saved copy of a password](update-password.png)

## Cloudinary

Choose **Account → Cloudinary** to save a console login. A password entry offers the [Cloudinary sign-in address](https://console.cloudinary.com/users/login) for Autofill. Choose **Developer secret → Cloudinary** to store credentials for a project and environment. The name `CLOUDINARY_URL` is ready to edit. Paste the credential into **Value**. The two entries share [one service and icon](../ASSETS.md#cloudinary-in-priva-161), and each appears in its own filter.

## Initial wording build

All 59 local tests passed, including six new tests for backup compatibility, backup history, import summaries, retry timing, secret validation and empty states.

All 18 selected device tests passed on the Infinix NOTE 12 (X670, Android 13) with an isolated QA vault. They covered account and developer secret workflows, service selection, linked accounts and chains, encrypted exports, import review, the generator, settings, feedback and navigation. Visual checks included light and dark themes and unlock messages at 200% text size.

The app picker used a temporary test app. Autofill prompts, biometric errors and clipboard operations used test data or simulated responses. No live sign-in, fingerprint scan or Android 16 Credential Manager test was performed. The QA packages were removed after testing. The official app on the phone was left unchanged.

Release lint reported zero errors and the existing `OldTargetApi` warning for target SDK 36. The signed APK passed the application ID, version, production certificate, permissions, backup exclusions, component and native library checks. The archived APK passed checksum verification.

- Application ID `app.priva.vault`
- Version `1.6.1` (24)
- APK SHA-256 `a40c291208c9d6c43ace31d917099152e973aeace644bb15563a5d888b9c1fab`

## Revised 1.6.1 (24) with Cloudinary

All 60 local tests passed on the revised sources. Coverage includes the new catalog size of 67, category and search behavior, the optional login suggestion and exclusion of secret values from search.

Eight checks passed on the Android 16 Infinix HOT 70 (X6895). The isolated QA package used synthetic credentials. No personal vault, live Cloudinary sign-in, API request, system Autofill configuration or fingerprint scan was needed.

| Check | Coverage |
| --- | --- |
| WindowPrivacyTest.cloudinaryAccountAndSecret | Find one match by domain and console alias. Save a [login in light mode](cloudinary-account.png) and a [secret in dark mode](cloudinary-secret.png). Verify the website, variable template, masked value, lock and unlock, and tab filters. |
| HomeTest.dockAndFavorites | Visit all 67 catalog tiles and check Home at different text sizes. |
| WindowPrivacyTest.catalogWorkflow | Check other services by name, alias and domain, including saved websites and linked accounts. |
| HomeTest.autofillWording | Review the simulated password update prompt. |
| HomeTest.backupWording | Review backup compatibility and a potential password removal. |
| WindowPrivacyTest.signInChains | Exercise linked services and encrypted export with sample data. |
| FlowTest.developers | Save, reopen, reveal and hide developer variables. |
| HomeTest.organizedBrowse | Check category sections, filters, favorites and search. |

The first Cloudinary check looked for the visible text “Secrets” in the accessibility tree. Using the tab’s accessible name “Developer secrets” fixed the test. The complete check passed on rerun with no app changes. Both temporary QA packages were removed.

Release lint found zero errors and the existing target SDK 36 warning. The production-signed APK passed the package, permission, component, backup exclusion and native library checks. The optimized build contains all 65 previous service drawables plus the Cloudinary icon.

On 19 December 2026, the HOT 70 received an in-place update from the earlier 1.6.1 (24) build. The signing certificate matched. Android retained the app ID, first installation time, data path and both storage directory identifiers. The installed APK matched the revised archive. The personal vault remained unopened.

- Revised APK SHA-256 `7c88b95dd9555a3f8e392efaa2a0ed70f5a4cc63ef52bf3222e714d7eea0c72b`
