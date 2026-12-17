# Password providers on Android 16

## Set up

Open **Settings → Autofill & passwords** and choose Priva in Android’s provider settings. Check both Autofill and Credential Manager. In Chrome 158 choose **Settings → Autofill and passwords → Autofill settings → Autofill using another service**, then restart Chrome when prompted.

- For an existing password, edit the account and use **Autofill → Link an app**. Confirm the exact installed package before saving. Only link an app you trust. To remove access, unlink it and save changes.
- For Chrome, add the full HTTPS login URL in **Website** under **Autofill**. Use the login host, including the subdomain. Priva doesn’t infer a website from an app or service name.
- Choose **Unlock Priva**, use a strong biometric or your vault passphrase and pick a matching account. Cancel to return without sharing a password. If no record matches, sign in manually and accept the system’s save prompt when available.
- Android decides when to offer saving. Review the destination and username in Priva before saving or updating. Updating a password changes it for every destination explicitly linked to that entry. It does not change the password on the server.

## Trust boundaries

The system binds each service using its own privileged permission. The private approval activity uses a separate locked vault session, including when the main app is unlocked. A suggestion carries no saved username or password. The pending intent has a random one-use action, expires after two minutes, and depends on process-local state. Autofill uses immutable intents. Credential Manager requires mutable intents to deliver the final framework request. Priva checks the final calling identity against PackageManager and any caller supplied at the query stage. Losing the process cancels the request.

Native matches require both the package name and the SHA-256 digest of its currently installed signing certificate. Multiple signers, missing packages and signing changes fail closed. Certificate pinning guarantees continuity with the app the user chose. It does not establish publisher reputation. No inferred app-to-site association, online Digital Asset Links request or network permission is used.

Website handling is limited to the signed release of Chrome for Android. The release certificate is pinned from [Google’s privileged caller list](https://www.gstatic.com/gpm-passkeys-privileged-apps/apps.json). Credential Manager origins go through AndroidX allowlist verification. Autofill checks the browser and the scheme and host reported in the AssistStructure. Android’s [web domain API](https://developer.android.com/reference/android/app/assist/AssistStructure.ViewNode#getWebDomain()) does not expose a separate port. Only exact HTTPS hostnames are used, without suffixes, wildcard matches or custom ports in saved URLs. Paths do not restrict a password to one page. Requests with missing browser identity, mixed origins or untrusted WebViews are declined.

Only password entries participate. Developer secrets, provider-only sign-ins, passkeys and OTP generation are out of scope. Ambiguous forms, multiple password fields, split sign-in pages and unsupported browsers may require manual entry. There is no credential index outside the encrypted vault. App links use plaintext payload schema 3 inside the unchanged encrypted envelope. Vaults and backups with those links require Priva 1.3.0 or later. Older vaults keep their previous format until an app link is added.

## Reproduce using synthetic data

Use a disposable Android 16 QA vault, without personal records. Build from the project root.

```sh
./gradlew -PprivaAcceptance :app:testAcceptanceUnitTest :app:assembleAcceptance :app:assembleAcceptanceAndroidTest
bash verification/autofill/client/build.sh /tmp/priva-testlogin.apk
```

The separate login fixture has no Internet permission and no vault access. Install the QA pair and fixture together. Run PasswordTest.identityAndPrivacy with a fresh QA vault and Chrome installed. Then start with empty QA storage, run PasswordTest.seed, select the QA providers temporarily and use the fixture. Use **Create login**, **Get login**, **Request fill** and **Check fill**. Submit the changed value and confirm the update. Check the resulting credential with Get login and run PasswordTest.verifyUpdated without resetting the QA vault. Restore both original providers and remove disposable apps. Never run the fixture with a personal vault as the destination.

## Android 16 verification

Physical Infinix HOT 70 (X6895, API 36), version 1.3.0 (11). The QA vault and login fixture had separate Android identities. The installed personal vault was never opened or modified.

| Check | Result |
| --- | --- |
| Local tests | 26 passed, including exact identity and username filtering, schema 1–3 and malformed data |
| Credential Manager | Created, updated and retrieved a synthetic password through Android’s system selector |
| Autofill | Saved, filled and updated a password. Cancelling a request left both fields empty |
| Persistence | Reopened the encrypted vault and checked one record, revision 2, the installed app pin and updated credential |
| Strong biometric | Enabled in QA and authenticated a fresh Autofill request. The fixture confirmed the updated values |
| Privacy | With main vault unlocked the request still started locked, filtered other sites, hid identifiers on lock, and rejected a repeated pending intent |
| Settings | Linked and unlinked a fixture app in the editor |
| Browser requests | Android framework create/get fixtures with Chrome’s installed signing certificate. Rejected HTTP, nonstandard port, userinfo, unrelated origin and false caller. Restricted usernames were honored |
| Live Chrome 158 | On [Selenium’s HTTPS demo](https://www.selenium.dev/selenium/web/login.html), the initial test filled only the password. Added exact web username field recognition and retested from the username field. Verified the demo username and a populated, masked password without submitting. Closed the demo tab. |
| Regression | 15 existing authorization, home, group, linked-account, developer, modal, lifecycle and navigation checks passed |

Android’s Google Autofill, Credential Manager and primary provider settings were restored and verified. The QA apps were removed. Chrome’s own **Autofill with Google** preference was restored and checked after restarting.

### QA screens

The following are synthetic Android view renders, captured only within QA while Android screenshot protection remained enabled. The website is a reserved test domain.

[Provider settings](ui-provider.png) · [Locked request](locked.png) · [Account selection](select.png)

### Release checks

The signed 1.3.0 APK (version code 11) passed the production certificate and content checks, the exact component and permission allowlist, backup and transfer exclusions, native library alignment and archive checksum. Release lint reported 0 errors and 23 warnings. APK SHA-256 is `9221b09ac4fb57709c6cd36b954f1aa303e7bebdc5430c68c75ccb6048277dee`.

Phone testing used the isolated QA application ID. The final manifest removes the unused legacy fingerprint permission added by AndroidX. Browser request, window privacy and authorization tests ran again after removal. Live fingerprint testing was performed before that manifest adjustment. The signed APK was not installed over the user's personal vault.
