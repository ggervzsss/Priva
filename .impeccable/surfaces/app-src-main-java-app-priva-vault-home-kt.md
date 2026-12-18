---
version: 1
slug: "app-src-main-java-app-priva-vault-home-kt"
primary_target: "app/src/main/java/app/priva/vault/Home.kt"
related_targets: []
---

# Vault
Mode: Operate. Everyday account lookup and environment-specific copy.

## Direction contract
THESIS: Find the entry by service, then confirm the household or environment before opening.
OWN-WORLD: Cobalt #164DE8, midnight #101C38, frost #F3F6FC, paper #FFFFFF, slate #50607A, amber #884509. Manrope headings over Android body text. A layered keyhole shield marks the private space.
STORY: Star an entry to pin a labeled shortcut above Browse. The original remains in its category.
FIRST VIEWPORT: Shield and Priva opposite generator, lock and settings on static glass. Filters above favorite circles with identifying captions. Separate opaque rows with 40 dp local artwork, title, label or environment, and chevron. A floating glass dock holds Search vault and a circular blue + above system insets.
FORM: Existing Material 3 Expressive identity. The user's sample in documents governs the home layout. Use static tints, highlights and layered edges. Never sample live content.
INTERACTION: The chosen tab settles with an expressive underline and tinted surface. Keep All, the Favorites star, Accounts and Secrets visible without swiping. All opens by default. Category titles align with the rows, with a trailing count and chevron. Choose a category inside Accounts or fold headings in All and Accounts. Search shows individual results and linked services. The dock stays in reach during scrolling and keyboard entry. Honor Reduce motion and Solid surfaces.
QUALITY: Preserve the account label under a favorite, distinguish Production, and retain the service name when the title differs. Artwork is a recognition aid only.

## Layout study
    Compact                  Expanded
    shield   key lock gear   shield key lock gear | detail
    filters                  filters             | service
    favorites with labels    labeled favorites   | environment
    category, count, rows    category, count     | fields
    [ search        + ]      [ search     + ]    |

Use fewer favorite columns as text grows and let long captions wrap. Match the sample's dock placement while preserving access to the last record and the Add action. This surface supersedes the older separate search and extended Add layout in the general design notes.

## Password generator
THESIS: Generate and copy a password from an empty or populated vault, independently of account creation.
OWN-WORLD: Place the key beside Lock on the glass bar. Keep Search and Add in the original dock. Use the existing generator panels and cobalt action.
STORY: Open the key or the named shortcut in Add. Adjust the options, refresh if desired and copy. Back returns to the vault.
FIRST VIEWPORT: Masked preview and accessible reveal and refresh controls. Length and character options sit above a glass Copy password dock on tall phones.
FORM: seed: none (pinned) “a standalone, general-purpose feature within Priva” and “the current separate generator is enough”
INTERACTION: Generate immediately. Retain only utility options, briefly acknowledge regeneration and copy, and honor reduced motion.
FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

The Home bar supersedes the older two-action description in DESIGN.md. Separate the key, Lock and Settings by 8 dp. The Add sheet offers Account, Developer secret and Password generator. Only the generator has a Copy password dock. At large text or short window heights Copy password follows the content in the scrolling column. Account forms accept manual input and paste.
