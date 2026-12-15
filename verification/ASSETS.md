# Offline service artwork

[Model.kt](../app/src/main/java/app/priva/vault/Model.kt) defines the stable IDs, names, aliases and categories. [ServiceMark.kt](../app/src/main/java/app/priva/vault/ServiceMark.kt) maps them to packaged Android vector drawables or local lettering. The picker, editor, vault, details and import review use the same mapping. Existing records need no migration. No icons are fetched or stored in a vault.

| Source | Resource names after `service_` | Use and credit |
|---|---|---|
| [Simple Icons 16.41.0](https://github.com/simple-icons/simple-icons/tree/16.41.0/icons) | apple, brevo, cloudflare, discord, facebook, firebase, github, gitlab, instagram, leaflet, messenger, netflix, railway, reddit, render, shopee, spotify, stripe, supabase, telegram, tidb, tiktok, vercel, whatsapp, x | Converted SVG paths using catalog colors. CC0 for the collection. Read the [brand disclaimer](https://github.com/simple-icons/simple-icons/blob/develop/DISCLAIMER.md). |
| [Devicon](https://github.com/devicons/devicon/blob/master/icons/google/google-original.svg) | google, also used for Google Auth | Converted multicolor vector. MIT, copyright 2015 konpa. |
| Locally drawn symbols and lettermarks | aws, bdo, billease, bpi, cimb, converge, gcash, geoapify, globe, gotyme, landbank, lazada, linkedin, maribank, maya, meralco, microsoft, pldt, primewater, unionbank, yahoo | Recognition aids based on service colors and shapes. GCash and Meralco use the user's home reference for visual direction. No pixels from the sample are bundled. |
| Local text in colored circles | No resource | Custom names and unrecognized IDs fall back to their first character. |

[Bundled notices](../app/src/main/assets/ServiceIcons.txt) are available through About Priva → Acknowledgments and licenses. The marks are used only to identify services beside their names. No endorsement or individual trademark clearance is claimed. Check provider terms before broader distribution.

| Other asset | Source | Terms |
|---|---|---|
| Priva shield | Original vector in res/drawable/priva.xml | Created for this project |
| Manrope variable font | [Google Fonts](https://github.com/google/fonts/tree/main/ofl/manrope) | SIL OFL 1.1, bundled Manrope.txt |
| UI controls | AndroidX Material icons core and selected outlined vectors from material-icons-extended-android 1.7.8 sources, package renamed | Apache 2.0, source headers and bundled Apache.txt |
| Body type | Android system | Provided by device |

Test screen captures use synthetic data only.
