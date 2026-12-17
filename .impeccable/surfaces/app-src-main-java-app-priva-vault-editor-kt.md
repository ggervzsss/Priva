---
version: 1
slug: "app-src-main-java-app-priva-vault-editor-kt"
primary_target: "app/src/main/java/app/priva/vault/Editor.kt"
related_targets: ["app/src/main/java/app/priva/vault/AppPicker.kt","app/src/main/java/app/priva/vault/LinkedAccounts.kt"]
---

# Account editor and Android app picker
Mode: Operate

## Direction contract
THESIS: Choose how to sign in, then see exactly where a password may go.
OWN-WORLD: Left aligned Manrope, ink #101C38 on frost #F3F6FC, cobalt #164DE8 and selected ice #DCE8FF. Opaque fields on a still glass canvas, adaptive to night use.
STORY: Recognize the service, nickname the account and choose one method. Inspect the full app package before linking. Save explicitly.
FIRST VIEWPORT: Glass back bar, 56dp service medallion, nickname and a single frosted sign-in selector with an icon, explanation and chevron. A cobalt save dock stays in reach on tall phones. The app list starts under a fixed search field with real icons beside package names.
FORM: seed: none (pinned) “Usability and Account Editor Refinements as you recommended” and “consistent with our Liquid Glass and Material 3 Expressive design”
INTERACTION: Expand in place to show other available methods, mark the current choice and collapse on selection or Back. A method change replaces the inputs on the shared axis. Selecting an app opens the secure confirmation and returns to the draft. Honor reduced motion.
FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

## Password entry and loading

The account form accepts typed or pasted passwords. The generator lives on Home. App list loading uses a single pulse across icon and text silhouettes, with still placeholders under Reduce motion.
