# Priva releases

Update `documents/Priva-Changelog.docx` as part of every new Priva release, including patches and prereleases. Complete this before reporting the release as finished.

- Keep one chronological entry per version. If a release is revised under the same version, update its existing entry.
- Verify the version name, Android version code and date against the release records. Summarize the changes that shipped and any relevant test results or limitations.
- Preserve the document’s formatting and earlier entries. Refresh the opening summary, version range and dates in the header and footer.
- Render the updated document and check the layout and release details before handing it over.

## Release commit message

After every Priva release, including patches and prereleases, automatically include a detailed, ready-to-copy commit message in the final response. Put it in a single fenced text block. Only create a Git commit if the user explicitly asks.

- Follow Conventional Commits with a concise, imperative `type(scope): summary` subject that names the Priva version.
- Leave a blank line, then briefly explain the purpose and impact of the release.
- Group changes under descriptive headings with action-led bullets. Match the sections to the changes that shipped and wrap body lines at about 72 characters.
- Include a testing and verification section with actual results and any relevant limitations. Check the message against the release diff and changelog.
- End with `Release: <versionName> (versionCode <versionCode>)` using the verified Android build details.
