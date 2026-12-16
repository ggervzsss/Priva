# Priva 1.2.0 · Smart Account Groups

## Finding an account

- In **All** or **Accounts**, tap a service with a count to see its accounts. Starred accounts come first. Open an account to see its details and manage its linked services.
- Tap **Add Google account** inside Google to start a new entry with Google selected. You can still change the service in the editor.
- Search and favorites open accounts directly. A star pins an individual shortcut while keeping that account in its service group.
- In **Settings → Appearance → Account organization**, choose **Show individual accounts** to turn grouping off. This is a local display preference.

A Google account used for Render stays under Google. The Render entry stays under Render and shows which Google identity signs in. Two Render accounts form their own group even if they use different providers. Developer secrets stay separate.

## Storage and privacy

Groups are calculated from unlocked records. They are never written into the vault or backup. Changing the display preference does not change the vault revision. Adding, editing, importing or deleting accounts recalculates membership. One remaining account opens directly.

Catalog entries use their service ID. Custom services match each other after trimming and collapsing whitespace and ignoring case. A custom name matching a built-in name stays separate from the catalog entry. Email domains and sign-in providers never determine membership.

The unlocked group page shows full usernames or email addresses to distinguish accounts. Home shortcuts retain masked identifiers when no label or custom title is available. The group route carries no service name. The existing screenshot and lock protections remain in place.

## Android 16 verification

The device was an Infinix HOT 70, model X6895, API 36. The captures below use synthetic data drawn by the secure acceptance activity. No personal vault was opened.

| [Home](home.png) | [Google](members.png) | [Render in dark mode](linked.png) |
| --- | --- | --- |
| ![Individual favorites above grouped and single entries](home.png) | ![Google accounts with separate linked-service counts](members.png) | ![Render accounts using different Google identities](linked.png) |

Build the isolated QA variant and local tests with the following command.

```sh
./gradlew -PprivaAcceptance :app:assembleAcceptance :app:assembleAcceptanceAndroidTest :app:testAcceptanceUnitTest
```

Target only the disposable `app.priva.vault.acceptance` app and its test package. Use fresh QA data for each scenario except the continuation methods below.

- **Upgrade** — Run `FlowTest#accounts` on 1.1.0, replace the QA app and its instrumentation in place with 1.2.0 and run `FlowTest#restart`. The test checked the remaining three entries, edited password, deletion, search and relock.
- **Groups** — Run `WindowPrivacyTest#smartGroups` followed by `WindowPrivacyTest#groupsRestart`. Coverage includes individual favorite shortcuts, account filtering, group counts, editing, direct search, preselected services, linked accounts, deletion down to a single account, preference persistence and locking. During measured group opening the test recorded no focus loss or privacy-cover frames.
- **Local tests** — All 21 tests passed. `AccountGroupsTest` covers starred members, developer secrets, custom names, linked services and a 2,000-record fixture. The existing format, hardening and linked-account suites also passed.
- **Home and accessibility** — `HomeTest#dockAndFavorites` verified scrolling through a 26-account group, the fixed dock, all service icons and a [custom group at 200% font scale](large.png) with reduced motion and solid surfaces. The original programmatic scroll did not bring the final developer row into view at 150% scale. The final test uses a touchscreen swipe and checks the same row for visibility.
- **Regression tests** — Account creation, restart, developer secrets, back and theme changes, linked accounts, custom identity conversion, secure windows, motion and feedback, Add continuity, confirmation continuity and interrupted confirmations passed. The final suite passed 14 distinct device tests, with an additional restart across the version upgrade.

## Release package

Build 10 passed release lint with zero errors and the same ten warnings as 1.1.0. The signed production APK matched the pinned certificate and passed manifest, payload and native library checks. All 47 service icon resources are present. Device testing used the separate acceptance build. After QA both test packages were removed and the personal installation remained on 1.1.0.

SHA-256 for the local archive `releases/1.2.0/Priva-1.2.0.apk` is `137638905d2a7b95f97d4f183dda659968e9ec4f64c7c5a476a200e9135b7684`.
