# Offline service artwork

Priva 1.5.4 includes [66 services and 65 separate marks](catalog/services.png). Google and Google Auth share a mark. The 19 December 2026 review covered all 48 previous entries and 18 additions. It replaced 30 resources used by 31 previous entries. All 48 original IDs and names remain unchanged. The gallery shows the local resources on a light background. It is a visual inventory, separate from the device tests.

[Catalog.kt](../app/src/main/java/app/priva/vault/Catalog.kt) pairs each stable ID with its name, aliases, category and bundled artwork. [ServiceMark.kt](../app/src/main/java/app/priva/vault/ServiceMark.kt) fits each image inside the same square, rounds full-bleed tiles and provides contrast for dark symbols. The service picker, editor, vault, groups, details and import review use this component. Custom and unknown services keep their local initials. Use **Edit → Change service** to switch a custom entry to a built-in service when available.

## Cloudinary in Priva 1.6.1

The catalog now has 67 services and 66 distinct marks. The Cloudinary entry appears in both service pickers under Developer tools. Search by name, Cloudinary Console, `cloudinary.com` or `console.cloudinary.com`. Priva bundles the [192 px console favicon](https://res.cloudinary.com/prod/image/upload/w_192/console/favicon.png) as [service_cloudinary.png](../app/src/main/res/drawable-nodpi/service_cloudinary.png). The [official sign-in page](https://console.cloudinary.com/users/login) provides both the icon and the optional login address.

An account can store a password or record a linked sign-in. The login address is only a suggestion. A separate developer secret starts with the editable variable name [CLOUDINARY_URL](https://cloudinary.com/documentation/cloudinary_cli). Its value combines the [API credentials and cloud name](https://cloudinary.com/documentation/finding_your_credentials_tutorial) and stays in the protected value field. You can also name variables individually. Priva makes no requests to Cloudinary.

## New services in Priva 1.5.4

Use the service name to open its official page. The Android column links to publisher listings when verified. A dash means no first-party Android app was confirmed. Unofficial clients and clearance guides are excluded. Android linking still requires the user to pick an installed app and approve its actual package and signing certificate.

| Service | Category | Android | Icon source |
|---|---|---|---|
| [Google Classroom](https://classroom.google.com) | Education | [Google Classroom](https://play.google.com/store/apps/details?id=com.google.android.apps.classroom) | [Google Play](https://play.google.com/store/apps/details?id=com.google.android.apps.classroom) |
| [PUP SIS](https://sis1.pup.edu.ph/student/) | Education | — | [PUP seal](https://www.pup.edu.ph/resources/images/logo200.png) |
| [Microsoft Teams](https://teams.microsoft.com) | Education | [Microsoft Teams](https://play.google.com/store/apps/details?id=com.microsoft.teams) | [Google Play](https://play.google.com/store/apps/details?id=com.microsoft.teams) |
| [Zoom](https://zoom.us/signin) | Productivity and development | [Zoom Workplace](https://play.google.com/store/apps/details?id=us.zoom.videomeetings) | [Google Play](https://play.google.com/store/apps/details?id=us.zoom.videomeetings) |
| [Expo](https://expo.dev/login) | Productivity and development | [Expo Go](https://play.google.com/store/apps/details?id=host.exp.exponent) | [Website icon](https://static.expo.dev/static/brand/app-icon-512x512.png) |
| [Figma](https://www.figma.com/login/) | Productivity and development | [Figma](https://play.google.com/store/apps/details?id=com.figma.mirror) | [Website icon](https://static.figma.com/app/icon/2/icon-192.png) |
| [Netlify](https://app.netlify.com/login) | Productivity and development | — | [Website icon](https://www.netlify.com/favicon/v2/apple-touch-icon.png) |
| [Docker](https://hub.docker.com) | Productivity and development | — | [Website icon](https://docs.docker.com/assets/images/favicon-192x192.png?v=2) |
| [McDonald's](https://www.mcdonalds.com.ph) | Fast food and restaurants | [McDonald's](https://play.google.com/store/apps/details?id=com.mcdonalds.mobileapp) and [McDelivery PH](https://play.google.com/store/apps/details?id=ph.mobext.mcdelivery) | [Google Play](https://play.google.com/store/apps/details?id=com.mcdonalds.mobileapp) |
| [Jollibee](https://www.jollibee.com.ph) | Fast food and restaurants | [Philippine listing](https://play.google.com/store/apps/details?id=com.jollibee) unavailable during live check | [Jollibee brand artwork from the US publisher listing](https://play.google.com/store/apps/details?id=com.olo.jollibeeusa) |
| [Iskolar ng Laguna](https://iskolar.laguna.gov.ph/login) | Government and public services | — | [Portal seal](https://iskolar.laguna.gov.ph/images/laguna_seal.png) |
| [National Bureau of Investigation](https://clearance.nbi.gov.ph) | Government and public services | — | [Bureau seal](https://nbi.gov.ph/uploads/2026/06/nbi-logo.png) |
| [Genshin Impact](https://genshin.hoyoverse.com) | Games | [Genshin Impact](https://play.google.com/store/apps/details?id=com.miHoYo.GenshinImpact) | [Google Play](https://play.google.com/store/apps/details?id=com.miHoYo.GenshinImpact) |
| [Wuthering Waves](https://wutheringwaves.kurogames.com) | Games | [Wuthering Waves](https://play.google.com/store/apps/details?id=com.kurogame.wutheringwaves.global) | [Google Play](https://play.google.com/store/apps/details?id=com.kurogame.wutheringwaves.global) |
| [Clash of Clans](https://supercell.com/en/games/clashofclans/) | Games | [Clash of Clans](https://play.google.com/store/apps/details?id=com.supercell.clashofclans) | [Google Play](https://play.google.com/store/apps/details?id=com.supercell.clashofclans) |
| [Call of Duty](https://www.callofduty.com) | Games | [Call of Duty: Mobile – Garena (PH)](https://play.google.com/store/apps/details?id=com.garena.game.codm) and [global edition](https://play.google.com/store/apps/details?id=com.activision.callofduty.shooter) | [Google Play](https://play.google.com/store/apps/details?id=com.garena.game.codm) |
| [Roblox](https://www.roblox.com/login) | Games | [Roblox](https://play.google.com/store/apps/details?id=com.roblox.client) | [Google Play](https://play.google.com/store/apps/details?id=com.roblox.client) |
| [Ely.by](https://account.ely.by) | Games | — | [Account favicon, traced pixel for pixel](https://account.ely.by/favicon.ico) |

[The province](https://laguna.gov.ph/) links to the Iskolar portal. [NBI](https://nbi.gov.ph/how-to-apply-nbi-clearance/) directs applicants to its clearance portal. PUP SIS uses the student module. Jollibee uses the Philippine website and the same bee and wordmark as the Philippine favicon. No foreign app is linked. Call of Duty uses the Garena mobile artwork for the Philippines and a single franchise entry.

Passwords can use an optional sign-in suggestion for PUP SIS, Zoom, Expo, Figma, Netlify, Iskolar ng Laguna, NBI, Roblox and Ely.by. The other new sites are references. Selecting any service leaves the website and app link empty. [PasswordPolicy.kt](../app/src/main/java/app/priva/vault/PasswordPolicy.kt) matches saved origins and app pins independently.

## Existing services

The audit compared local artwork with publisher app icons and website marks. App artwork comes from the icon on the linked listing. Websites supply touch icons, favicons and marks. The [Simple Icons 16.41.0 collection](https://github.com/simple-icons/simple-icons/tree/16.41.0/icons) supplies the retained single-color paths. See its [brand disclaimer](https://github.com/simple-icons/simple-icons/blob/develop/DISCLAIMER.md).

| Service | Resource after `service_` | Decision and source |
|---|---|---|
| Apple | `apple` | Keep Simple Icons vector, checked against [publisher](https://www.apple.com/) |
| AWS | `aws` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.amazon.aws.console.mobile) |
| BDO | `bdo` | Replace with [Google Play](https://play.google.com/store/apps/details?id=ph.com.bdo.retail) |
| BillEase | `billease` | Replace with [Google Play](https://play.google.com/store/apps/details?id=ph.billeasev2.mobile) |
| BPI | `bpi` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.bpi.ng.app) |
| Brevo | `brevo` | Keep Simple Icons vector, checked against [publisher](https://app.brevo.com/) |
| CIMB Bank PH | `cimb` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.cimbph.app2022) |
| Cloudflare | `cloudflare` | Keep Simple Icons vector, checked against [publisher](https://www.cloudflare.com/) |
| Converge | `converge` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.convergeict.gofiber) |
| Discord | `discord` | Keep Simple Icons vector, checked against [publisher](https://play.google.com/store/apps/details?id=com.discord) |
| Facebook | `facebook` | Keep Simple Icons vector, checked against [publisher](https://play.google.com/store/apps/details?id=com.facebook.katana) |
| Firebase | `firebase` | Replace with [Website icon](https://www.gstatic.com/devrel-devsite/prod/v44f2b410b630921124fa07b0778c464f7712d8f06e1bd27c873fa41e09eb5079/firebase/images/touchicon-180.png) |
| GCash | `gcash` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.globe.gcash.android) |
| Geoapify | `geoapify` | Replace with [Website icon](https://www.geoapify.com/icons/icon-192x192.png) |
| GitHub | `github` | Keep Simple Icons vector, checked against [publisher](https://github.com/) |
| GitLab | `gitlab` | Replace with [Website icon](https://about.gitlab.com/images/ico/favicon-192x192.png) |
| Globe | `globe` | Replace with [Google Play](https://play.google.com/store/apps/details?id=ph.com.globe.globeonesuperapp) |
| Google | `google` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.google.android.googlequicksearchbox) |
| Google Auth | `google` | Share the updated Google mark for [OAuth](https://developers.google.com/identity/protocols/oauth2) |
| GoTyme Bank | `gotyme` | Replace with [Website icon](https://www.gotyme.com.ph/static-assets/images/favicon.ico) |
| Instagram | `instagram` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.instagram.android) |
| LANDBANK | `landbank` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.landbank.mobilebanking) |
| Lazada | `lazada` | Replace with [Website icon](https://www.lazada.com.ph/favicon.ico) |
| Leaflet | `leaflet` | Replace with [Website icon](https://leafletjs.com/docs/images/favicon.svg) |
| LinkedIn | `linkedin` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.linkedin.android) |
| MariBank | `maribank` | Replace with [Website icon](https://banking-aka-storage.maribank.ph/seabank/ph/cmps-website/page-resource/live/static/20261218/20_00_00__bg86e9/ph/favicon-ph.png) |
| Maya | `maya` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.paymaya) |
| Meralco | `meralco` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.mymeralco.online) |
| Messenger | `messenger` | Keep Simple Icons vector, checked against [publisher](https://play.google.com/store/apps/details?id=com.facebook.orca) |
| Microsoft account | `microsoft` | Keep the [four-color Microsoft mark](https://account.microsoft.com/) |
| Netflix | `netflix` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.netflix.mediaclient) |
| PLDT | `pldt` | Replace with [Website icon](https://my.pldthome.com/favicon.png) |
| PrimeWater | `primewater` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.pavi.mobile.primewater) |
| Railway | `railway` | Keep Simple Icons vector, checked against [publisher](https://railway.com/) |
| Reddit | `reddit` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.reddit.frontpage) |
| Render | `render` | Keep Simple Icons vector, checked against [publisher](https://render.com/) |
| Shopee | `shopee` | Keep Simple Icons vector, checked against [publisher](https://play.google.com/store/apps/details?id=com.shopee.ph) |
| Spotify | `spotify` | Keep Simple Icons vector, checked against [publisher](https://play.google.com/store/apps/details?id=com.spotify.music) |
| Stripe | `stripe` | Replace with [Website icon](https://images.stripeassets.com/fzn2n1nzq965/4vVgZi0ZMoEzOhkcv7EVwK/8cce6fdcf2733b2ec8e99548908847ed/favicon.png?w=180&h=180) |
| Supabase | `supabase` | Replace with [Website icon](https://supabase.com/favicon/apple-icon-180x180.png) |
| Telegram | `telegram` | Keep Simple Icons vector, checked against [publisher](https://play.google.com/store/apps/details?id=org.telegram.messenger) |
| TiDB Cloud | `tidb` | Keep Simple Icons vector, checked against [publisher](https://tidbcloud.com/) |
| TikTok | `tiktok` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.zhiliaoapp.musically) |
| UnionBank | `unionbank` | Replace with [Google Play](https://play.google.com/store/apps/details?id=com.unionbankph.online) |
| Vercel | `vercel` | Keep Simple Icons vector, checked against [publisher](https://vercel.com/) |
| WhatsApp | `whatsapp` | Keep Simple Icons vector, checked against [publisher](https://play.google.com/store/apps/details?id=com.whatsapp) |
| X | `x` | Keep Simple Icons vector, checked against [publisher](https://play.google.com/store/apps/details?id=com.twitter.android) |
| Yahoo | `yahoo` | Replace with [Website icon](https://s.yimg.com/cv/apiv2/icons/yahoo.png) |

[Bundled notices](../app/src/main/assets/ServiceIcons.txt) are available through About Priva → Acknowledgments and licenses. The marks identify services. No endorsement or individual trademark clearance is claimed. Check publisher terms before broader distribution. The app makes no icon requests and stores no images in vaults or backups.

| Other asset | Source | Terms |
|---|---|---|
| Priva shield | Original vector in res/drawable/priva.xml | Created for this project |
| Manrope variable font | [Google Fonts](https://github.com/google/fonts/tree/main/ofl/manrope) | SIL OFL 1.1, bundled Manrope.txt |
| UI controls | AndroidX Material icons core and selected outlined vectors from material-icons-extended-android 1.7.8 sources, package renamed | Apache 2.0, source headers and bundled Apache.txt |
| Body type | Android system | Provided by device |

Test screen captures use synthetic data only.

## Priva 1.5.4 verification

On 19 December 2026, 47 local tests passed. Catalog tests check IDs, exact names and aliases, website search, category membership, grouping, linked accounts and the separation of service metadata from Autofill access.

Five instrumentation tests passed on the Android 16 Infinix HOT 70 using an isolated QA vault. No personal account or live service sign-in was used.

| Test | Coverage |
|---|---|
| HomeTest.dockAndFavorites | Visited all 66 service tiles. Checked light, dark and scaled text on Home. |
| HomeTest.organizedBrowse | Checked category filtering, section collapse, search and favorites. |
| WindowPrivacyTest.catalogWorkflow | Found PUP SIS by host, selected its website, saved McDo without a website and found WuWa and MS Teams by alias. Verified the saved records after lock and unlock, then filtered Games. |
| WindowPrivacyTest.linkedAccounts | Created and edited a linked service and navigated to its identity. |
| WindowPrivacyTest.autofillSetup | Verified optional website selection and confirmed, saved and removed a link to the disposable login app. |

The first workflow run assumed unlocking would always go to Home. The corrected test checks the restored detail and returns to Home before filtering. The first app-link run timed out looking for the missing login fixture. It passed after installing the fixture. No system provider or biometric settings changed.

QA renders show [education and productivity](catalog/education.png), [restaurants, government and games](catalog/games.png) and the [Games filter](catalog/filter.png). The linked identity in the filter example is synthetic and makes no claim about supported sign-in providers.

The signed 1.5.4 APK (22) retained all 65 expected drawable names after shrinking. The release checks passed for the signing certificate, package, permissions, backup exclusions and native alignment. Lint reported zero errors and one OldTargetApi warning for the Android 16 target. The HOT 70 received an in-place update from 1.5.3 (21). The installed APK matched SHA-256 `f4f3b2a7452ab5a335488aa934c2f561697d8b7170c40925b3954a58013e764f`. Android retained the application ID, first installation time, data path and both storage directory identifiers.
