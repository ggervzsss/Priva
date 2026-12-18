# Priva 1.1.0 · Linked Accounts

## Record a sign-in

1. Choose **Add → Account**, select a service such as Render, then choose **Sign in with another account**.
2. Tap **Choose an account** and select an existing account by email or username. To add an identity, choose a provider under **Add an identity** or type a custom provider name into search.
3. Enter an optional service username, nickname, website or notes. Save the service. A new identity is saved in the same transaction and can be reused for other services.

Search for the service to see the exact sign-in identity. Search by provider, nickname or email to find connected services. Favorites have a provider badge. Open **View Google account** on Render to see all services recorded for that specific Google identity. **Link another service** starts a new entry with the provider selected. For an existing service, edit its sign-in method.

Each service has one primary method. An identity can have a saved password or just an identifier. In 1.1.0, a service that relied on another identity could not itself be a provider. [Sign-in Chains](../sign-in-chains/README.md) added this option in 1.6.0. Priva works offline and records the links you enter. Editing these entries has no effect on a provider's website or its actual permissions.

## Changes and recovery

- Review any warning before converting a password entry. Confirming removes its password from the current vault. Copies in older backups remain.
- To delete an identity, first edit or remove every dependent service. You can remove a stored password without removing the identity.
- Existing vaults and backups remain readable. Snapshots with new fields require Priva 1.1.0 or newer. The outer encryption format and key handling remain unchanged.
- During import, include each linked identity or keep a matching local one. **Keep both** assigns a new ID to the incoming copy and redirects imported links to that copy. Local entries that you skip keep their links. Import blocks choices that would orphan a service or silently substitute another identity.

## Android 16 verification

The physical Infinix HOT 70 (X6895, API 36) ran the disposable acceptance package. The installed personal app remained separate. Screens below are synthetic renders from the secure QA activity.

| [Home](linkedhome.png) | [Render](linkedservice.png) | [Google](identity.png) |
| --- | --- | --- |
| ![Provider badge on Vercel](linkedhome.png) | ![Render with a work identity](linkedservice.png) | ![Two linked services](identity.png) |

Also see the [provider picker](providers.png), [identity search](linkedsearch.png) and [dark theme](linkeddark.png).

- **Upgrade** — Run `FlowTest#accounts` on 1.0.4, update the QA package in place, then run `FlowTest#restart` on 1.1.0. The three remaining synthetic records, edited password, deletion and search survived the update.
- **Links** — [WindowPrivacyTest](../../app/src/androidTestAcceptance/java/app/priva/vault/WindowPrivacyTest.kt) exercises creation of a second Google identity, linking Render and Vercel, blocking provider deletion, renaming, searching, reassigning, locking, unlocking, exporting and reading back the encrypted snapshot. The protected identity confirmation recorded no focus loss or covered draws.
- **Custom identity** — The second test discards an unfinished custom identity, creates a new link, cancels password removal and then confirms conversion. Run `linkedAccounts` and `customAndConversion` separately with clean disposable QA data.
- **Format** — [LinkedAccountTest](../../app/src/test/java/app/priva/vault/LinkedAccountTest.kt) checks schema validation, dependency integrity, search and import conflicts. [FormatTest](../../app/src/test/java/app/priva/vault/FormatTest.kt) exercises encrypted v1 and mixed v2 snapshots with synthetic accounts and developer secrets.

## Build 9 results

All 17 JVM tests and 12 Android 16 instrumentation tests passed. Device coverage included the two new linked account flows, existing account and developer secret editing, restart, back navigation, themes, home, secure windows, motion and feedback, Add, confirmation continuity and interruption. The QA packages were removed after testing. The personal installation remained on 1.0.4.

Release lint reported zero errors and ten existing warnings. The signed release APK matched the pinned certificate, passed the manifest and native library checks, and retained all 47 service icon resources. The device tests used the acceptance variant. The production APK was verified locally.

SHA-256 for the archived Priva-1.1.0.apk is `2245712e007dee03b986036acf694f10ae1f03d8113671222b27618416b12a2b`.
