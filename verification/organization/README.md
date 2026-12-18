# Priva 1.5.0 and 1.5.1 · Smart Vault Organization

## Finding a record

- **All** shows favorite shortcuts followed by Browse. Every saved entry belongs to one section in Browse, including starred accounts and developer secrets. The section count includes each member of a service group.
- **Accounts** shows just account sections. Tap a section heading to collapse or expand it in both views. **Secrets** and the **Favorites** star go straight to their entries.
- In 1.5.1 the four tabs stay in view. Open **Accounts → All categories** to filter by category when two or more contain logins. Choosing a category shows its entries even if its section is folded. Tap **×** to return to all accounts. Priva does this automatically if the selection disappears or only one category remains.
- Search stays within the selected filter. Results open individual records, including those inside folded sections. Searching for a provider can also show **Linked services**. Clear search to return to the list.

## Classification and privacy

The catalog assigns accounts to Work, Banking, Social, Utilities, Shopping or Tools. Custom services and unknown IDs go to Other. A Render login using Google stays under Developer tools. An API key stored for the same service stays under Developer secrets. Banking covers existing bank, wallet and credit logins.

The service grouping switch in Settings → Appearance still controls whether accounts for one service share a row. Category selection and collapsed sections live in the unlocked UI. Locking clears them. No category data is added to the vault, backups or search index.

## NOTE 12 examples from 1.5.0

The isolated QA activity drew these views with synthetic entries on the Infinix NOTE 12 (X670). The secure window flag remained enabled. The images are scaled for the table.

| All | Work collapsed | Banking in dark mode |
| --- | --- | --- |
| ![Shortcut grid and complete categories](organized.png) | ![Wallet visible in Favorites and Banking](collapsed.png) | ![Banking filter with two login entries](banking.png) |

## Verification of 1.5.0 on 18 December 2026

All 37 JVM tests passed. The four new organization tests cover category membership, custom and unknown services, filters, grouped counts, favorite shortcuts and provider search. The independent Python reader decoded the writer fixture and rejected a modified authentication tag.

Device testing used only the NOTE 12 (Android 13, API 33, user 0) and the isolated acceptance package. All 13 distinct 1.5.0 checks passed. Fingerprint authentication and Android 16 were outside this run.

| Checks | Coverage |
| --- | --- |
| AcceptanceTest#upgrade | Create an encrypted vault and backup with 1.4.4 using AcceptanceTest#outbound. Install 1.5.0 in place. Verify the file bytes after unlock, restore all six entries and reopen a saved change. |
| HomeTest#organizedBrowse, #dockAndFavorites | Collapse and reopen sections, filter and return from details, clear search to restore position, remove the last item in a category, open a favorite and scroll a 26-account group. Exercise light, dark, solid surfaces, reduced motion and text scales up to 200%. |
| DeviceTest#expandedEmptyStates, #nativeFormat | Simulate a 960 dp split view on the phone. Check empty filters, encrypted backup round trips and the secure window flag. |
| FlowTest#accounts, #restart | Create, review duplicates, edit and delete accounts, restart and search by alias. |
| WindowPrivacyTest#smartGroups, #groupsRestart, #linkedAccounts | Verify provider matches, direct favorites, service membership, individual account mode and filter reset on lock. |
| WindowPrivacyTest#passwordEditor, #customAndConversion, #motionAndFeedback | Open starred accounts, keep the password through a rename, convert a custom identity and check navigation and feedback. |

Run each restart check in a separate instrumentation process after its setup test, keeping the QA data between them. The first combined run scheduled groupsRestart before smartGroups. Separate, ordered runs passed. An older test expected one GitHub row after starring it. The updated test taps the first occurrence in Favorites and the organization test confirms the complete category listing.

## Release package for 1.5.0

Priva 1.5.0 (versionCode 18) targets Android 16 and supports Android 13. Release lint reported zero errors and the existing OldTargetApi warning. The signed APK passed the application ID, manifest, permissions, backup exclusions, native library and pinned production signer checks. All 170 original package entries matched after signing.

Both temporary QA packages were removed from user 0. The NOTE 12 had no prior official install. The new installation of app.priva.vault matched the archived APK byte for byte by SHA-256 and was left unopened.

SHA-256 for the signed APK in `releases/1.5.0/` is `0bc5bee363c8b830e275a76b31441c9b4edb2d27a6e6f22877a7fc4d8b5a3c84`.

## Priva 1.5.1

The 18 December 2026 patch (build 19) opens on All, followed by the Favorites star, Accounts and Secrets. The four tabs wrap to two rows at large text sizes. Category headings keep the entry count and disclosure arrow. The category selector lives under Accounts so that a subset such as Banking & wallets never competes with the main tabs. Back closes the expanded selector without changing the selection.

| Light theme | Dark theme |
| --- | --- |
| ![Favorites immediately after All, with text category headings](all-151.png) | ![Categories and service logos in dark mode](dark-151.png) |

| Category list | Filtered accounts | Linked service |
| --- | --- | --- |
| ![Categories under Accounts](categories-151.png) | ![Banking and wallets with a clear action](banking-151.png) | ![Render account with a link to its Google identity](linked-151.png) |

**Copy** stays on direct login identifiers and passwords, the standalone password generator and developer variable names and values. A linked service shows its username, sign-in identity and website as reference text. Follow **View Google account** to copy the actual login.

**Discard changes** returns to **Choose a service** when creation started there. Selecting another service starts a fresh form. A linked service created from an identity retains the original sign-in account. Editing a saved entry still returns to its details. Adding from a service group still returns to that group. **Keep editing** preserves the draft.

### Original build

The isolated QA activity rendered these scaled views with synthetic records on the Android 13 NOTE 12. The original build passed all 37 JVM tests and seven device checks.

- AcceptanceTest#upgrade opened the 1.5.0 vault and backup produced by AcceptanceTest#outbound, verified all six entries and reopened a saved change.
- HomeTest#organizedBrowse checked the positions of All, Favorites and Accounts, switched between Favorites and All, collapsed a section and verified search and filter restoration. HomeTest#dockAndFavorites covered the dock, large type, reduced motion and service artwork.
- DeviceTest#expandedEmptyStates and #nativeFormat covered the split layout, empty favorites and the encrypted backup format.
- WindowPrivacyTest#smartGroups and #groupsRestart checked favorite shortcuts, service groups, linked accounts and reset on lock.

Fingerprint authentication and Android 16 were outside this patch run.

Release lint found zero errors and the existing OldTargetApi warning for target SDK 36. The signed APK passed the manifest, backup exclusions, native library and production certificate checks. Updating the official 1.5.0 installation in place retained its Android app UID, first installation time, data directory and credential-encrypted directory inode. The installed SHA-256 matched the archived APK. The personal vault stayed closed.

SHA-256 for the original 1.5.1 APK is `50742379077e0bbff81336057a31d6b56a197df85e6cc746e8af97c3c1f98d43`.

### Revised build 19

The revision keeps the same version name and Android version code. The device checks used only synthetic records in the isolated acceptance package on the NOTE 12. The generator test used a simulated clipboard. No fingerprint prompt or Android 16 test was required for this run.

| Checks | Coverage |
| --- | --- |
| AcceptanceTest#upgrade | Use #outbound on the original 1.5.1 QA app, then replace it in place. Check the unchanged vault bytes after unlock, all six records in the encrypted backup and a saved change after reopening. |
| FlowTest#discardToPicker | Exercise system and toolbar Back with account and developer drafts. Keep editing, discard, pick a different service and check that the identifier, project and hidden values are empty. Exit the picker without saving anything. |
| WindowPrivacyTest#linkedAccounts, #customAndConversion | Remove redundant copy actions on Render. Open the Google identity to copy its identifier. Preserve the source identity when switching services after discard. Drop a pending custom identity. |
| WindowPrivacyTest#windows, #confirmationContinuity, #quickReturn | Check secure windows, focus through discard and copy confirmations, and returning to the original details after discarding an edit. |
| WindowPrivacyTest#passwordEditor, HomeTest#generatorCopy, FlowTest#developers | Check direct credential actions, generator copy approval and developer variable controls. |
| WindowPrivacyTest#smartGroups, #groupsRestart | Return to the group from Add Google account, clear the category on lock and reopen the saved groups. |
| FlowTest#backAndTheme | Cancel a Back gesture, keep editing, discard, leave the picker and verify that inactivity locks the vault. |
| HomeTest#organizedBrowse, #dockAndFavorites | Check the four tabs, select and clear a category, return from details, restore scroll after search, remove categories and check large text and reduced motion. |
| DeviceTest#expandedEmptyStates, #nativeFormat | Check empty filters in the split layout and the native encrypted backup round trip. |

All 38 JVM tests and 17 checks on the revised QA build passed. The host stopped collecting output during the first home screen run. The four home and device checks passed when repeated together. Both temporary QA packages were removed.

The production signer matched the pinned certificate and the original build. All 169 APK entries matched after signing. The application ID, version, permissions, backup exclusions and native libraries passed the release checks. The original APK is archived in `releases/1.5.1-before-navigation/`.

Release lint reported zero errors and the existing OldTargetApi warning for target SDK 36. Only the NOTE 12 received this in-place revision. Android retained the app UID, first installation time, data directory and credential-encrypted directory inode. The personal vault stayed closed.

The installed APK and `releases/1.5.1/Priva-1.5.1.apk` share SHA-256 `b8ae8c248dbac12ddd1bd9ecfb250c9aa5311e2a45efd0c2ed1a51a371ba5d56`.
