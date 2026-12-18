# Priva 1.6.0 — Sign-in Chains

## Record how you sign in

1. Save the Google account you use. An identity without a saved password also works.
2. Add or edit GitHub. Under **How do you sign in?**, choose **Sign in with another account** and select the saved Google account.
3. Add or edit Render the same way and select GitHub. The provider picker shows which Google account GitHub uses. A nickname helps distinguish accounts that share a service.
4. Open Render to follow the path to GitHub or Google. Open Google and expand **Through GitHub** to find indirect services. Search for the Google email to see its dependent services across the vault, or narrow the results with a filter.

Back restores expanded branches, **View all** and your place in the list. Leaving the account entirely or locking the vault clears those choices. A recent unlock can reopen the last account with a fresh view.

Each account can use one provider and serve any number of other entries within the vault limit. Changing a link updates every path that uses it. Priva asks before changing the sign-in path of dependent services. To remove a provider, first move its direct dependents to another sign-in method.

Priva records the relationships you enter. It cannot authorize, revoke or verify a connection with an external service. The password stays on its own account. Linking GitHub to Google never makes the Google password available to GitHub or Render through Autofill.

## Compatibility

Existing vaults open without conversion. A vault or backup that contains nested links requires Priva 1.6.0 or newer. A file with only single-level relationships continues to use its previous format. See the [file contract](../SECURITY.md#file-contract) for import and validation rules.

## Regression checks

Run the following Gradle tasks from the project root.

```sh
./gradlew -PprivaAcceptance :app:testAcceptanceUnitTest \
    :app:assembleAcceptance :app:assembleAcceptanceAndroidTest
```

The [chain tests](../../app/src/test/java/app/priva/vault/SignInChainsTest.kt) use synthetic data. They cover fan-out, filtered search, exact Autofill destinations, schema selection, out-of-order imports, conflicting branches and a 2,000-account path with a cycle variant.

For the device checks, use the isolated `app.priva.vault.acceptance` package with a fresh QA vault for each test. The editor conversion test uses the [disposable login fixture](../autofill/client). The browser tests use synthetic requests. No change to the system credential provider is needed.

- Run `WindowPrivacyTest#signInChains` to create Render → GitHub → Google. Open GitHub, follow the link to Google and return to Render through the expanded branch. Back should return to the original list.
- Run `linkedReturnState` with six direct links and an indirect service. Check the returning row's vertical position and both expansions, then verify a new visit and a fresh unlock each reset the list.
- Run `servicePickerMotion` to measure the incoming title after initial selection, service changes, cancellation and reselection. In a left-to-right layout, a new form enters from the right. Closing a picker opened from the form brings it back from the left.
- Reassign GitHub from Personal to Work. Check that Render follows the new path and leaves the previous email’s results. Lock and reopen the QA vault, then verify the decrypted contents of a fresh encrypted export.
- Run `linkedAccounts`, `smartGroups`, `editorMethods` and `customAndConversion` for existing one-hop accounts, grouped accounts, password removal and custom identities.
- Run `PasswordTest#identityAndPrivacy` and `PasswordTest#browserRequests` to check destination filtering and the protected authorization screen.

## Android 16 on Infinix HOT 70

The isolated QA activity rendered these examples with synthetic data and screenshot protection enabled. The official vault was never opened for testing.

| Render | GitHub | Google |
| --- | --- | --- |
| ![Render uses GitHub, which uses Google](chain.png) | ![GitHub uses Google and supplies sign-in for Render](chain-middle.png) | ![Google with the GitHub branch expanded](chain-branch.png) |

See the [provider picker](chain-picker.png) and [dark theme](chain-dark.png).

## Build 23 results

On 19 December 2026 all 53 local tests and the seven Android checks listed above passed. The only test device was an Infinix HOT 70 (X6895) running Android 16. An earlier QA build failed to open a different account on the same detail route. The revised build tracks visited account IDs in the unlocked session. The nested, single-level and grouped navigation tests all passed after that change.

The Android checks used the acceptance variant, including a synthetic login app for the editor test. The test packages were removed afterward. The checks did not involve a live third-party sign-in, a fingerprint prompt or the personal vault.

Release lint reported zero errors and the existing OldTargetApi warning for target SDK 36. The signed APK passed the production certificate, manifest, backup exclusion and native library checks. The in-place update from 1.5.4 (22) retained the app ID, first installation time, data path and both data directory identifiers. The installed APK matched the archive byte for byte.

The initial 1.6.0 APK, archived before the navigation revision, had SHA-256 `ece8b8b8a4ffb3a300ca5fc678569b51512ab1f0a44c166753c24364dea892fc`.

## Navigation revision, still build 23

The first build collapsed **Through GitHub** when the Google detail page left the screen. The revised version keeps expansion flags, account IDs and list offsets for each visit in the unlocked navigation stack. It does not keep a record, password field or reveal state in the trail.

The editor previously treated every switch to a form as Back. It now distinguishes the first service choice from a picker opened inside the form. The shared motion, edge-following predictive Back preview and reduced-motion setting remain in place.

### HOT 70 results on 19 December 2026

- Both the toolbar and an injected edge swipe restored the same Render row within one pixel after expanding six services and **Through GitHub**. Cancelling Back kept Render open. Leaving the account or locking and reopening reset the list.
- In 14 editor transitions, the incoming title was 19 pixels right of its final position on forward navigation and 19 pixels left on return at 48 ms of controlled animation time. The checks covered new accounts, linked services, developer secrets, service changes, the provider picker, the Android app picker and discard.
- Across the completed toolbar, left-edge, right-edge and dark reduced-motion runs, all 81 steps reached the expected screen. Both direct and indirect returns kept the branch open. The 1,156 observed draws kept focus and the secure flag with no privacy cover. All 940 measurable toolbar samples kept their height and vertical position.
- Two preliminary left-edge runs stopped early. Android's notification shade took focus once and Priva covered the vault. Another injected swipe immediately after cancellation produced no draws and stayed on GitHub. Three complete left-edge runs then passed, including that sequence. The cause of the missed swipe is unconfirmed.
- Separate light and dark checks sampled 308 frames each using controlled Compose time. Every sample contained foreground and background content. Sampling cannot rule out a flash between frames or in the system compositor.

The permanent regression tests are in `WindowPrivacyTest`. Additional gesture and frame measurements used temporary instrumentation against identical application sources. No production code collects these measurements.

### Revised production APK

The revised 1.6.0 (23) passed all 53 local tests and release lint with zero errors and the existing SDK 36 warning. The production-signed APK passed the manifest, backup exclusion and native library checks. The in-place update on the HOT 70 kept the original app ID, first installation time, data path and both data directory identifiers. The installed APK matched the revised archive byte for byte.

SHA-256 for the revised Priva-1.6.0.apk is `0e2ff9f28a71f6f0088380e05881defcbee435554819222cefdbd086c11efc3d`.
