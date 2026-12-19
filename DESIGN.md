---
name: Priva
description: An offline Android vault for logins and developer secrets.
colors:
  primary: "#164DE8"
  on-primary: "#FFFFFF"
  primary-container: "#DCE8FF"
  on-primary-container: "#09359D"
  background: "#F3F6FC"
  surface: "#FFFFFF"
  on-surface: "#101C38"
  on-surface-variant: "#50607A"
  surface-container: "#E9EFFA"
  surface-container-high: "#E2EAFA"
  outline: "#667694"
  outline-variant: "#DAE2EF"
  production: "#FFE6CC"
  on-production: "#884509"
  dark-primary: "#AEC7FF"
  dark-on-primary: "#06265E"
  dark-primary-container: "#233F78"
  dark-on-primary-container: "#DCE8FF"
  dark-background: "#0D1423"
  dark-surface: "#182238"
  dark-on-surface: "#F3F6FC"
  dark-on-surface-variant: "#BECBE1"
  dark-surface-container: "#202D45"
  dark-surface-container-high: "#293754"
  dark-outline: "#97A8C5"
  dark-outline-variant: "#354564"
  dark-production: "#583016"
  dark-on-production: "#FFD7AA"
typography:
  display-small: {fontFamily: "Manrope, sans-serif", fontSize: "36px", fontWeight: 745, lineHeight: "44px", letterSpacing: "-0.45px"}
  headline-medium: {fontFamily: "Manrope, sans-serif", fontSize: "28px", fontWeight: 745, lineHeight: "36px", letterSpacing: "-0.45px"}
  headline-small: {fontFamily: "Manrope, sans-serif", fontSize: "24px", fontWeight: 745, lineHeight: "32px", letterSpacing: "-0.45px"}
  title-large: {fontFamily: "Manrope, sans-serif", fontSize: "22px", fontWeight: 745, lineHeight: "28px", letterSpacing: "-0.45px"}
  title-medium: {fontFamily: "Manrope, sans-serif", fontSize: "16px", fontWeight: 745, lineHeight: "24px", letterSpacing: "0px"}
  body-large: {fontFamily: "Roboto, sans-serif", fontSize: "16px", fontWeight: 400, lineHeight: "24px", letterSpacing: "0.5px"}
  body-medium: {fontFamily: "Roboto, sans-serif", fontSize: "14px", fontWeight: 400, lineHeight: "20px", letterSpacing: "0.25px"}
  label-large: {fontFamily: "Roboto, sans-serif", fontSize: "14px", fontWeight: 600, lineHeight: "20px", letterSpacing: "0.1px"}
  label-medium: {fontFamily: "Roboto, sans-serif", fontSize: "12px", fontWeight: 500, lineHeight: "16px", letterSpacing: "0.5px"}
rounded:
  inner: "5px"
  production: "6px"
  round: "16px"
  outer: "20px"
spacing:
  seam: "4px"
  compact: "8px"
  gap: "12px"
  row: "14px"
  panel: "16px"
  edge: "20px"
  section: "24px"
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.title-medium}"
    rounded: "{rounded.round}"
    height: "56px"
  button-alternative:
    textColor: "{colors.on-surface-variant}"
    typography: "{typography.title-medium}"
    rounded: "{rounded.round}"
    height: "52px"
  button-text:
    textColor: "{colors.primary}"
    typography: "{typography.label-large}"
  button-add:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.title-medium}"
    rounded: "{rounded.round}"
    height: "56px"
  field:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body-large}"
    rounded: "{rounded.round}"
  search:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body-large}"
  top:
    textColor: "{colors.on-surface}"
    typography: "{typography.title-large}"
    padding: "6px 8px"
  filter-selected:
    backgroundColor: "{colors.primary-container}"
    textColor: "{colors.on-primary-container}"
    typography: "{typography.title-medium}"
    padding: "8px 12px"
  environment:
    backgroundColor: "{colors.primary-container}"
    textColor: "{colors.on-primary-container}"
    typography: "{typography.label-medium}"
    padding: "4px 9px"
  environment-production:
    backgroundColor: "{colors.production}"
    textColor: "{colors.on-production}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.production}"
    padding: "4px 9px"
  record:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    typography: "{typography.title-medium}"
    padding: "15px 14px"
  record-selected:
    backgroundColor: "{colors.surface-container-high}"
  panel:
    backgroundColor: "{colors.surface}"
    rounded: "{rounded.round}"
---
# Priva design system

## Overview

**Creative North Star** “The private address book”

Priva uses familiar names and initials to help people find an entry. A second line identifies the account or environment before anyone opens a record.

Material 3 Expressive gives the vault its rounded controls and grouped rows. A blue shield with a white keyhole marks the vault. The top bar carries a faint Liquid Glass tint. Every value sits on a solid surface.

**Key characteristics**

- Bold service names with quieter, readable context
- Cobalt actions and pale blue selections
- Opaque fields with separate reveal and copy controls

## Colors

- **Primary** pairs cobalt actions with white content. Selected filters use dark blue on frost. The open record uses the subtler high container tone.
- **Production** pairs dark amber with peach. Other environments use the primary container. Material error colors identify validation failures and destructive actions.
- **Neutrals** place midnight text and slate captions on white panels over a cool background. Use outline for fields and outline variant for dividers.
- **Dark mode** uses pale blue actions, navy surfaces and light captions. Use device colors switches the Material palette. The shield, service marks and Production treatment retain their own colors.

**The Production Rule.** Show the warning triangle and the word Production together in both themes.

## Typography

Token dimensions use pixels for previews at unit density and default text scale. In Compose, use sp for type and dp for layout. Button heights are minimums.

Use bundled Manrope Bold with the weight axis set to 745. Display small names the vault on welcome. Headline medium identifies the app and major tasks. Headline small introduces an item or empty state. Title large names pages and sections. Title medium identifies rows, filters and primary actions.

Use Android’s default Material sans for body and labels. Body large carries values and input. Body medium carries captions and help. Label large serves text actions and label medium serves environments and private field labels.

## Layout

Use a 20 dp content inset. Keep 14 dp between the service mark and text. Let captions and tags wrap as text grows. Keep all four Home tabs visible. Use two rows at large text sizes or narrow widths. Give icon actions and filters at least 48 dp in each direction.

- At 700 dp, welcome places the shield and introduction beside the actions.
- At 840 dp, a populated vault splits into list and detail panes with weights of 1 and 1.1. A new vault stays in one centered column up to 580 dp wide. A filtered list with no matches keeps both panes and offers Show all items or Clear search and filters.
- Standard scrolling pages cap at 580 dp and the editor at 600 dp. Leave 104 dp below the list so the final row can scroll clear of Add.

## Elevation & Depth

Group flat surfaces by tone and spacing. Let Material handle elevation for floating actions and overlays. The top bar blends primary container, background and surface container diagonally, with a 47% surface overlay and an 82% surface divider. Solid surfaces replaces the gradient with the surface color.

**The Opaque Field Rule.** Keep search, inputs and credential panels opaque in every appearance setting.

## Shapes

Panels, fields and full-width actions share rounded corners (16 dp). Group rows with larger outer corners (20 dp), small inner corners (5 dp) and narrow gaps (4 dp). Search, selected filters and ordinary environment tags are pill shaped. Production has tighter corners (6 dp).

## Components

- **Fingerprint unlock** keeps the locked panel in place during the Android prompt and authenticated read. Keep the passphrase field empty and inactive until cancellation or failure. Show the vault only after authentication and focus checks.
- **Top bar** pairs the shield and name with Lock and Settings. Interior pages use Back, a flexible title and contextual actions.
- **Actions** use a filled button for the main task, an outline for alternatives and a text button for contextual actions. Disable form actions while busy. Add floats at the trailing bottom edge of the list.
- **Search and filters** show Clear search when a query exists. A cobalt underline and frost tint mark the selected filter. Keep All, Favorites, Accounts and Secrets below the top bar while the list scrolls. In Accounts, show a frosted category selector when two or more categories contain logins. Keep Accounts selected as the user narrows the list. All opens by default. Remember the last category when returning to Accounts. Tapping Accounts again or clearing the selector returns to all categories. The Favorites star fills when selected.
- **Browse** groups rows beneath collapsible category headings. Align each Manrope title with the leading edge of the rows. Place a quiet entry count and rotating disclosure arrow at the trailing edge. Reserve service artwork for records and shortcuts. Keep rows on opaque surfaces. Count individual entries inside service groups. A single category filter shows its entries directly.
- **Records** use a service monogram (40 dp in lists, 56 dp in detail) with a 34% corner radius. A filled star marks a favorite. Keep its caption in the shortcut grid and keep the original entry in Browse.
- **Fields** use an outline that thickens from 1 to 2 dp on focus. Show errors beside the affected field. Mask hidden values with eight dots. Provide Copy on the account’s own sign-in identifier and password, the generator and each developer variable name and value. Present websites and linked-service details as text. Link directly to the sign-in account.
- **Motion** uses a spring for filter tint and animates list changes. When a new form replaces the previous step immediately, slide it 16 dp into place at full opacity. Reserve overlapping fades for page changes where the outgoing page is still visible. Reduce motion switches filters instantly, removes row animation and opens Add in a dialog in place of a sheet.
- **Feedback** appears in a single bottom overlay inside the secure window. Keep the header, list position and input layout steady. Use the inverse surface, a tonal check or warning icon and a 48 dp close target for warnings and longer notices. Leave space above the dock and keyboard. Keep authentication guidance and field validation next to the relevant controls.
- **Back navigation** keeps the glass background still and both pages at full size. Fade the outgoing page as it moves 16 dp and bring the previous page in from 32 dp away. Orient the slide to the swipe edge for gestures and the layout direction for buttons. Let Android drive progress and cancellation. Skip the slide and fade when Reduce motion is on.

## Interface wording

- Call a saved account or developer secret an **item** when either type can appear. A **service** is the app or site. An **account** is one saved set of sign-in details for that service. An **account nickname** distinguishes accounts, such as Personal and Work.
- Under **Sign-in details**, use **Password**, **Another account** or **Email or username only**. A saved link shows the **Sign-in account** or a short **Via Google** caption. **Linked services** shows the other direction. Use **Sign-in chain** for multiple steps. Priva cannot tell whether a session is active.
- Use **unlock** for opening Priva and **verify** for authorizing an action. Specify **vault passphrase**, **backup passphrase** or **password** according to what the user needs. Reserve **Autofill** for filling in credentials in an app or on a website.
- **Export encrypted backup** creates a file. **Import backup** brings items into an existing vault. **Restore backup** starts a new vault. Distinguish proposed changes from completed results and describe what stays in previous backups.
- Use sentence case and action verbs on controls. Tell people which copy changes, what they might lose and how to proceed. Keep passwords and secret values out of feedback and accessibility labels.

## Do's and Don'ts

- **Do** keep the service and account or environment visible together.
- **Do** label each icon action with its purpose and target for accessibility.
- **Don't** expose a credential in a list caption or preview.
- **Don't** use color alone to distinguish Production.
