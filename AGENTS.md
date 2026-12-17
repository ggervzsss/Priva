# Priva releases

Update `documents/Priva-Changelog.docx` as part of every new Priva release, including patches and prereleases. Complete this before reporting the release as finished.

- Keep one chronological entry per version. If a release is revised under the same version, update its existing entry.
- Verify the version name, Android version code and date against the release records. Summarize the changes that shipped and any relevant test results or limitations.
- Preserve the document’s formatting and earlier entries. Refresh the opening summary, version range and dates in the header and footer.
- Render the updated document and check the layout and release details before handing it over.

## Automatic installation on the connected phone

After each Priva app implementation, build and test the release, then automatically install the verified, production-signed APK on the user's connected phone when it is ready. This is standing authorization. Do not ask for routine installation confirmation. Follow any explicit build-only or skip-install instruction for that task. Documentation-only changes do not require a build or installation.

- Use the user's designated phone, currently the Infinix HOT 70 (X6895) running Android 16. Check the live ADB connection, device identity and active Android user. Target the phone explicitly by serial. Never guess between devices or install on an emulator.
- Verify the APK's application ID (`app.priva.vault`), version, checksum and production signing certificate. For an update, confirm signing compatibility and avoid downgrades. Skip installation if the exact APK is already installed.
- Preserve the existing vault and passwords. Use an in-place update with `adb -s <serial> install --user 0 -r <signed-apk>`. Never uninstall the official app, clear its data or substitute a debug or QA build. Keep all tests on isolated QA data.
- Verify the installed version and APK checksum, and confirm the existing app's installation and data directory identifiers were retained. Do not unlock or inspect the personal vault.
- Report the installation result before the release commit message. If the phone is unavailable, the target is ambiguous or safe installation is blocked, retain the signed APK and describe what prevented installation.

## Release commit message

After every Priva release, including patches and prereleases, automatically include a detailed, ready-to-copy commit message in the final response. Put it in a single fenced text block. Only create a Git commit if the user explicitly asks.

- Follow Conventional Commits with a concise, imperative `type(scope): summary` subject that names the Priva version.
- Leave a blank line, then briefly explain the purpose and impact of the release.
- Group changes under descriptive headings with action-led bullets. Match the sections to the changes that shipped and wrap body lines at about 72 characters.
- Include a testing and verification section with actual results and any relevant limitations. Check the message against the release diff and changelog.
- End with `Release: <versionName> (versionCode <versionCode>)` using the verified Android build details.
