# Priva 1.3.1 · Account editor

## Add or edit an account

Pick a service. Priva uses the service name as the title. Tap the pencil to customize it. Existing custom titles remain editable. Use **Account nickname** for a short distinction like Personal or Work. It uses the existing label field and remains searchable.

Tap the current method under **How do you sign in?** to expand the list inside the editor. New standalone accounts start with **Password**. A checkmark identifies your current choice. Tap a different method to switch, or tap the current one or Back to collapse without changing it. Opening the list hides any revealed password.

| How you sign in | What to save |
| --- | --- |
| Password | Email or username and the account’s own password. Optionally set up autofill below. |
| Sign in with another account | Choose the exact identity you use, such as your work Google account for Render. You can add it here if it’s missing. |
| Identity only | Just the email or username. You can use this identity for other services and add a password later. |

An account already used by other services can switch between Password and Identity only. Choosing another provider for it would create a chain, so that choice is hidden. Changing a saved password entry to either non-password method requires confirmation and removes its password and app link from the vault. The change has no effect on your login at the service.

**Website** and **Notes** are separate optional fields. Notes never participate in autofill. On a non-password entry the website is for reference only.

## Autofill destinations

In a password entry, enter the full HTTPS login URL for Chrome. Check the displayed hostname. All paths on that host share the match. A different subdomain needs its own match. An address that does not qualify stays available for reference.

Twelve built-in services have offline URL suggestions. Tap **Use** to put one into the empty Website field. Check the address and save the entry. A service name, logo, or nickname alone never authorizes a fill. Custom services do not inherit these suggestions.

For Android, tap **Link an app**. Browse all eligible launcher apps or search by app name or package. Priva excludes itself and handles Chrome through Website. Check the package before confirming. Only link an app you trust. The signature is checked again when you confirm and on each fill. Tap **Save changes** to persist the link. To change apps, unlink the current app, select another and save. Cancelling the picker returns to your draft.

One record can match one Android app and one website. Both use the same password. See [provider setup](../autofill/README.md) to enable Priva in Android and Chrome. This update leaves the vault and backup formats unchanged.

## Android 16 verification

The physical Infinix HOT 70 (X6895, API 36) ran 18 checks using the separate acceptance package and synthetic records. No system password provider or browser preferences were changed. Browser and credential checks used synthetic framework requests. This run did not repeat the live Chrome or fingerprint sessions from 1.3.0.

| Coverage | Passing tests |
| --- | --- |
| Account editor | WindowPrivacyTest.autofillSetup, editorMethods, linkedAccounts, customAndConversion |
| Accounts and groups | FlowTest.accounts, restart, developers, backAndTheme, WindowPrivacyTest.smartGroups, groupsRestart, HomeTest.dockAndFavorites |
| Modals, navigation and feedback | WindowPrivacyTest.addContinuity, confirmationContinuity, interruptedConfirmation, motionAndFeedback |
| Authorization and identity | FlowTest.authorization, PasswordTest.browserRequests, identityAndPrivacy |

The local suite passed 27 tests including all 12 suggestions, explicit website matching and rejection of implicit autofill. For device reproduction, build the acceptance variants with `-PprivaAcceptance`, install the disposable [login app](../autofill/client/) and follow the [acceptance guide](../ACCEPTANCE.md). Use fresh acceptance storage for each method except the paired restart checks. The picker test scrolls to list index 8 on a phone with at least eight eligible apps, then filters to the synthetic package before capturing the view.

The selector tests cover the active choice, both Back controls, hidden password values, reselecting the current method, switching methods, preserving a draft, cancelling the removal warning, and blocking provider chains. The window trace recorded no focus loss or privacy cover during dropdown interactions. At 200% text with solid colors and reduced motion, the test scrolled to Identity only, selected it and verified Save was reachable.

The images below are QA renders of the protected Android activity. They use synthetic records, and screenshot protection remains enabled.

| Password | Linked service | Identity only |
| --- | --- | --- |
| ![Password editor](edit.png) | ![Linked Google account](linkededitor.png) | ![Identity only in dark theme](identityonly.png) |

| Expanded list | Dark theme |
| --- | --- |
| ![All three sign-in methods](choices.png) | ![Sign-in list with password hidden](methods.png) |

| Search | Confirm | Linked app |
| --- | --- | --- |
| ![Filtered app list](apps.png) | ![Confirm package](confirmapp.png) | ![Linked app in the draft](linkedapp.png) |

## Release artifact

The signed 1.3.1 APK (version code 12) passed the production certificate, package, permission, component, local storage, native library alignment and service icon checks. SHA-256 is `895fd9cf0ad61c083df3f44e35e8caf527350a0e6ff044fdc04eec4c2bb419cc`. Release lint reported 0 errors and 23 warnings. The earlier 1.3.1 build with radio buttons was archived separately.

Device tests used the isolated QA variant. After testing, the three disposable packages were removed. The signed APK updated the official 1.3.0 installation in place. The installed APK hash matched the archive. Android retained the original app ID, data directory, credential and device storage inodes and first installation time. The personal vault was never opened for verification.
