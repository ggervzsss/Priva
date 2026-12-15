# Priva 1.0.1 home screen

The home screen follows [the supplied reference](../../documents/Priva%20Sample%20Home%20Screen.png). Search and the circular Add control share a dock above the bottom inset. Only the list scrolls, so the last entry can move fully above the controls. The account label or masked identifier stays visible under each favorite. A developer entry keeps its environment tag. Sections retain alphabetical order.

[Glass.kt](../../app/src/main/java/app/priva/vault/Glass.kt) draws highlights and edges over static colors. The top bar, favorite buttons, records and dock use the existing Material Expressive theme. Tab selection uses the theme's spatial and color motion specs. Solid surfaces removes the glass effect. Reduce motion makes filter changes immediate and keeps the existing dialog alternative to the animated Add sheet. No live content is captured for either effect.

[ServiceMark.kt](../../app/src/main/java/app/priva/vault/ServiceMark.kt) looks up stored service IDs. Google and Google Auth share a mark. A custom entry keeps its initial even if its title matches a catalog service. Choose Edit → Change service to switch such an entry to catalog artwork. See the [asset inventory](../ASSETS.md).

## Reproduce on Android 13 and 16

Use a disposable QA installation per the [acceptance guide](../ACCEPTANCE.md). Run [HomeTest](../../app/src/androidTestAcceptance/java/app/priva/vault/HomeTest.kt) before the account tests. Only this synthetic test replaces the activity composition with sample records. It checks the secure window flag and renders the app content into the QA cache without changing system-wide settings.

```sh
./gradlew -PprivaAcceptance :app:assembleAcceptance :app:assembleAcceptanceAndroidTest :app:testAcceptanceUnitTest
adb -s "$DEVICE" install --user 0 -r app/build/outputs/apk/acceptance/app-acceptance.apk
adb -s "$DEVICE" install --user 0 -r app/build/outputs/apk/androidTest/acceptance/app-acceptance-androidTest.apk
adb -s "$DEVICE" shell am instrument --user 0 -w -e class app.priva.vault.HomeTest app.priva.vault.acceptance.test/androidx.test.runner.AndroidJUnitRunner
```

The home test switches between light, dark, 150% solid and 200% dynamic text layouts. It checks the Gmail alias, clears search, filters favorites, opens a detail view, moves to the end of a long list, compares the dock position, opens Add and visits all 48 services in the account picker. The separate FlowTest methods use a persistent synthetic QA vault and the normal activity.

## Device results

16 December 2026. Priva QA 1.0.1 (5), physical devices over wireless ADB. Timings cover the full instrumentation methods. All six runs reported one successful test each.

| Device | HomeTest | FlowTest accounts | FlowTest restart |
|---|---:|---:|---:|
| Infinix X670, Android 13 | 18.477 s | 27.993 s | 3.957 s |
| Infinix HOT 70 X6895, Android 16 | 16.743 s | 31.707 s | 6.735 s |

The account flow created four synthetic accounts, checked duplicate handling, edited one login and deleted another. A fresh process verified the stored values, alias lookup and search clearing on lock. The JVM suite passed 11 tests.

| Android | Light | Dark | Solid, 150% text | Dynamic, 200% text | Catalog |
|---|---|---|---|---|---|
| 13 | [Light](android-13-light.png) | [Dark](android-13-dark.png) | [Solid](android-13-large.png) | [Dynamic](android-13-double.png) | [Picker](android-13-picker.png) |
| 16 | [Light](android-16-light.png) | [Dark](android-16-dark.png) | [Solid](android-16-large.png) | [Dynamic](android-16-double.png) | [Picker](android-16-picker.png) |

## Signed APK and upgrade

The 1.0.1 (5) release APK passed signing, payload comparison for 444 entries, package validation and resource inspection. All 47 referenced vector files and the bundled notices were present in the optimized APK. Release lint reported zero errors and ten existing warnings. The APK uses the same certificate as [1.0.0](../stable/RESULTS.md).

The HOT 70 received an in-place update from the verified 1.0.0 APK. Android retained the original install timestamp. The installed package reported 1.0.1 (5), cold launch succeeded and the installed APK matched the archived SHA-256 digest `8cd76e5ae1cc5ab95e7875d1f0cba7a78a4f84e823944440519a8f9bab50a8aa`. The personal vault was never unlocked for testing. Both QA installations were removed. The Android 13 phone received no official update.
