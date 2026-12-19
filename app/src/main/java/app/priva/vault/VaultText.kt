package app.priva.vault

internal const val emailIssue = "Enter an email or username of up to 320 characters."
internal const val appVerificationIssue =
    "Autofill is blocked. The app is unavailable or its signature has changed."

internal fun secretIssue(value: String, password: Boolean): String? = when {
    value.isEmpty() -> if (password) "Enter a password." else "Enter a value."
    !value.validUnicode() -> "Check for invalid characters."
    !value.validSecret() -> "Use at most 16 KB of text. Some characters take more space than others."
    else -> null
}

internal fun deletionWarning(developer: Boolean): String {
    val scope = if (developer) "This deletes the developer secret and all its variables from Priva."
        else "This deletes only the copy in Priva. Your account at the service won’t change."
    return "$scope You can’t undo this. Existing backups keep their copies."
}

internal fun emptyVaultMessage(empty: Boolean, filter: VaultFilter, query: String) = when {
    empty -> "Tap + to add your first account or developer secret."
    query.isNotBlank() -> "No matching items"
    filter == VaultFilter.Favorites -> "Tap the star on an item to add it to Favorites."
    filter == VaultFilter.Accounts -> "No accounts yet"
    filter == VaultFilter.Secrets -> "No developer secrets yet"
    else -> "No items in this category"
}

internal fun itemCount(size: Int) = if (size == 1) "1 item" else "$size items"

internal fun retryMessage(milliseconds: Long): String {
    val seconds = (milliseconds + 999) / 1000
    return if (seconds == 1L) "Try again in 1 second." else "Try again in $seconds seconds."
}

internal fun backupStatus(vault: Vault) = when {
    vault.lastExport == null -> "No backup recorded"
    vault.revision != vault.backedUp -> "Changes since last backup"
    else -> "No changes since last backup"
}

internal fun restoreRequirement(vault: Vault): String? {
    val version = when (Payload.schemaFor(vault)) {
        4L -> "1.6.0"
        3L -> "1.3.0"
        2L -> "1.1.0"
        else -> return null
    }
    return "New backups of this vault require Priva $version or later to restore."
}

internal fun importSummary(choices: List<Choice>, completed: Boolean = false): String {
    val added = choices.count { it == Choice.Add || it == Choice.Both }
    val replaced = choices.count { it == Choice.Replace }
    val skipped = choices.count { it == Choice.Skip }
    return if (completed) "Import complete. Added $added, replaced $replaced, skipped $skipped."
        else "Add $added, replace $replaced, skip $skipped"
}
