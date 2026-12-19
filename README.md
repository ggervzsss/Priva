# Priva 1.6.1

A single-device Android vault for logins and named developer variables. The app runs offline. The source brief and home screen reference are in [documents](documents/).

Version 1.6.1 (24) clarifies [sign-in details, backups and security prompts](verification/wording/README.md). Choose **Another account** to record a link, or **Email or username only** to save an account without a password. Open a saved service to see its **Sign-in account**. Backup guidance now accounts for sign-in chains. [Cloudinary](verification/ASSETS.md#cloudinary-in-priva-161) is available for both accounts and developer secrets.

Version 1.6.0 (23) adds [Sign-in Chains](verification/sign-in-chains/README.md). A saved account can use one provider and be the provider for several other services. Open Render to see its path through GitHub to Google, or expand **Through GitHub** on Google to see the services that depend on it. Searching by Google email finds the whole branch. Back keeps your expanded sections and scroll position until you leave that account or lock the vault. Selecting a service for a new entry slides the form in from the right. Backups with nested links need Priva 1.6.0 or later.

Version 1.5.4 (22) adds 18 services in five new categories. Search **Choose a service** for a name, an alias like McDo or WuWa, or a website like sis1.pup.edu.ph. Browse and the Accounts category selector use the same groups. Existing custom accounts keep their names and initials. To use catalog artwork, edit the account and change its service. Website suggestions remain optional. [View all 66 icons](verification/catalog/services.png) or [check the websites, Android listings and sources](verification/ASSETS.md).

Version 1.5.3 (21) keeps pages full size when you swipe back from either edge. The slide follows the gesture and reverses if you cancel. The toolbar button and Android Back key keep their existing slide and fade. **Reduce motion** skips these page animations. Warnings, confirmations and backup details float near the bottom of the screen without moving the header. Tap × to dismiss a warning or a longer notice. [HOT 70 gesture and toast checks](verification/motion/predictive-back.md).

Version 1.5.2 (20) reuses sorted rows while the vault stays unlocked. Return to a tab, account category or service group to pick up where you left off. Tap Accounts again or use **×** to clear a category. Changes to entries or grouping reset saved positions. Locking releases the browsing data. Switching from a service picker to a form now keeps the next step visible from the first frame. [Fingerprint unlock](verification/unlock/README.md#fingerprint-handoff-in-152) keeps the empty lock screen steady until Home is ready. [HOT 70 measurements and checks](verification/performance/README.md).

Version 1.5.1 (19) keeps All, the Favorites star, Accounts and Secrets in view. Choose **Accounts → All categories** to narrow logins when more than one category is available. For linked services, open the sign-in account to copy credentials. Websites and linked usernames stay visible as reference text. Discarding a new entry started from **Choose a service** returns to that picker with the draft cleared. [NOTE 12 examples](verification/organization/README.md#priva-151).

Version 1.5.0 (18) introduced [Smart Vault Organization](verification/organization/README.md). Tap a heading in All or Accounts to fold that section. Favorites are shortcuts, so starred entries still appear in Browse. Search opens individual matches and clearing it returns to your place. Organization stays local to the unlocked session.

Version 1.4.4 (17) records each passphrase attempt before checking it so an interruption cannot erase a guess. If Android cannot confirm a write, Priva asks you to check storage and retry. The [maintenance update](verification/maintenance/README.md) also updates the backup parser, Android libraries and build tools. Existing vaults and backups keep their encryption and file formats.

Version 1.4.3 (16) keeps the locked screen visible behind the fingerprint prompt. Priva removes the passphrase input during authentication. Choose **Use passphrase** to return to your masked draft. Authentication guidance stays beside the relevant control. [Unlock checks](verification/unlock/README.md) cover the handoff and feedback.

Version 1.4.2 (15) removes the ten-second timer from the eye button. Tap again to hide a value. The generator keeps your choice when you refresh, change the length or toggle character types. Leaving the screen, switching apps or locking Priva hides the value.

Version 1.4.1 (14) moves the [password generator](verification/password-generator/README.md) from account forms to Home. Tap the key or choose **+ → Password generator**. Set the length and character types, then tap **Copy password** to paste it anywhere. This works with an empty vault. The utility remembers settings only.

Version 1.4.0 (13) added an [offline password generator](verification/password-generator/README.md) to password accounts. In **Settings → Security**, the inactivity timeout now includes time away from Priva. Use **Lock now** before handing over an unlocked phone. Loading placeholders follow **Reduce motion**.

Version 1.3.1 (12) simplified the [account editor and app picker](verification/account-editor/README.md). Add a nickname to distinguish accounts. Tap the dropdown under **How do you sign in?** to choose **Password**, **Sign in with another account** or **Identity only**. Passwords can have a website and one linked Android app. Search or browse the full list of eligible apps, check the package name and confirm before saving.

Version 1.3.0 (11) added [Android Autofill and Credential Manager](verification/autofill/README.md) for passwords. Open **Settings → Autofill & passwords** to configure Android. Link an installed app or add the exact HTTPS login website to a password entry. Every fill requires a fresh unlock and account selection. App links require Priva 1.3.0 or later to restore.

Version 1.2.0 (10) added [Smart Account Groups](verification/smart-groups/README.md). All and Accounts automatically group two or more accounts for the same service. Search results and favorites still open individual records. Switch to **Settings → Appearance → Show individual accounts** to see each account within its category.

Version 1.1.0 (9) added [Linked Accounts](verification/linked-accounts/README.md). Choose **Sign in with another account** when adding or editing an account to record the exact identity you use for sign-in. Open that identity to see its services. Priva reads previous vaults and backups. Files with linked accounts, identities without passwords, websites or notes require 1.1.0 or later.

Version 1.0.4 (8) fixed [confirmation dialog flicker](verification/dialogs/README.md). Version 1.0.3 (7) fixed the Add sheet flash and introduced [navigation motion and action feedback](verification/motion/README.md). Version 1.0.2 (6) extended the [home screen](verification/home/README.md) appearance to the rest of the app. [Window tests and sample views](verification/interior/README.md) cover the new dialog and privacy behavior. This is a personal build. Independent human cryptographic review is deferred. No public rollout has taken place. Use synthetic data for verification. See [1.0.0 results](verification/stable/RESULTS.md), [signing and recovery](verification/stable/SIGNING.md), [RC1](verification/rc1/README.md), [Beta](verification/beta/README.md) and the [preview report](verification/RESULTS.md).

Signed APKs and checksums are archived by version in `releases/`. The original 1.0.0 signed artifacts and human review ZIP are archived in `releases/1.0.0/` outside Gradle's build tree. They are excluded from source control. Run `(cd releases/1.0.0 && sha256sum -c SHA256SUMS)` to verify the local copies. The review archive includes the signed artifacts and project source. Share it privately with the selected reviewer.

## Build

From a trusted checkout on the configured Linux signing account, build an installable update with one command.

```sh
./gradlew assembleRelease
```

Install **`app/build/outputs/signed/release/Priva.apk`** after Gradle reports success. The task signs and checks the APK with the existing production identity. A fresh clone on this account needs no copied project settings or manual signing step. The build detects a complete SDK in `~/Android/Sdk` if the default system SDK is missing or incomplete. The first build may need network access for dependencies.

Use `./gradlew bundleRelease` for `app/build/outputs/signed/release/Priva.aab`, or `./gradlew assembleRelease bundleRelease lintRelease` for both artifacts and lint. Each build replaces its own verified output. The separate `apk/release/` and `bundle/release/` directories contain unsigned Gradle inputs. The build does not install, archive or publish anything.

On another computer, see [signing setup and recovery](verification/stable/SIGNING.md). A clone contains the public certificate. The private signing key and password stay on the authorized account. For a development build with its own application ID (`app.priva.vault.debug`), use JDK 17, Android SDK Platform 37.1, Build Tools 36.0.0 and the checked-in Gradle wrapper. The app targets Android 16 (API 36).

```sh
./gradlew assembleDebug testDebugUnitTest assembleDebugAndroidTest
```

## Verification

Current device testing is scoped to Android 16 (API 36). The install range remains Android 13 and newer.

The JVM suite exercises the portable format using Bouncy Castle as the test KDF. The Android tests exercise the shipped Argon2Kt implementation. The independent Python reader expects only the public synthetic records.

```sh
uv run --with 'cryptography>=44' verification/interop.py app/build/test-vectors/writer.priva.json
```

For device tests, follow the [acceptance guide](verification/ACCEPTANCE.md). It uses a dedicated QA package so an existing preview vault stays isolated. Never run instrumentation on a personal installation.

## Code map

- [Session](app/src/main/java/app/priva/vault/Session.kt) owns session generation, expiry, reveal, pending imports, proof of identity and mutation state.
- [Repository](app/src/main/java/app/priva/vault/Repository.kt) serializes storage and cryptographic work. [Crypto](app/src/main/java/app/priva/vault/Crypto.kt) owns KDF and encryption contexts. [Format](app/src/main/java/app/priva/vault/Format.kt) handles bounded JSON.
- [Model](app/src/main/java/app/priva/vault/Model.kt) contains the catalog, validation, search and conflict logic.
- [Files](app/src/main/java/app/priva/vault/Files.kt) and [Platform](app/src/main/java/app/priva/vault/Platform.kt) isolate platform access.
- [MainActivity](app/src/main/java/app/priva/vault/MainActivity.kt) hosts the lock boundary and navigation. Screens share the [component library](app/src/main/java/app/priva/vault/Components.kt).

See [security notes](verification/SECURITY.md) and the [asset inventory](verification/ASSETS.md).

## Design and review

Keep [PRODUCT.md](PRODUCT.md), [DESIGN.md](DESIGN.md), the token file in `.impeccable/design.json` and the surface brief in `.impeccable/surfaces/` with the project. The [home screen report](verification/home/README.md) shows the 1.0.1 layout. The [original test report](verification/RESULTS.md) retains earlier phone and tablet renders. Run the additional instrumentation method `#expandedEmptyStates` to exercise empty and filtered results in an expanded window with standard and doubled text.
