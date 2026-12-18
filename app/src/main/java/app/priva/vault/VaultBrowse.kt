package app.priva.vault

internal enum class VaultFilter(val label: String, val title: String = label) {
    All("All","Browse"), Accounts("Accounts"), Secrets("Secrets","Developer secrets"), Favorites("Favorites"),
    Work("Work","Accounts & work"), Banking("Banking","Banking & wallets"),
    Social("Social","Social & messaging"), Utilities("Utilities","Utilities & internet"),
    Shopping("Shopping","Shopping & entertainment"), Tools("Tools","Developer tools"),
    Other("Other","Other accounts");

    fun accepts(record: Record) = when (this) {
        All -> true
        Accounts -> !record.dev
        Favorites -> record.favorite
        else -> record.category == this
    }

    val tab: VaultFilter get() = if (this in tabs) this else Accounts

    fun resolve(categories: List<VaultFilter>) = when {
        this in tabs -> this
        categories.size > 1 && this in categories -> this
        else -> Accounts
    }

    companion object {
        val tabs = listOf(All,Favorites,Accounts,Secrets)
        fun accountCategories(records: List<Record>): List<VaultFilter> {
            val present = records.mapTo(mutableSetOf()) { it.category }
            return entries.filter { it !in tabs && it in present }
        }
    }
}

// The entry kind wins over the catalog. A Render login and a Render API key
// belong in different sections, even when the login uses Google to sign in.
internal val Record.category: VaultFilter get() = if (dev) VaultFilter.Secrets else when (service.category) {
    ServiceCategory.Work -> VaultFilter.Work
    ServiceCategory.Banking -> VaultFilter.Banking
    ServiceCategory.Social -> VaultFilter.Social
    ServiceCategory.Utilities -> VaultFilter.Utilities
    ServiceCategory.Shopping -> VaultFilter.Shopping
    ServiceCategory.Tools -> VaultFilter.Tools
    ServiceCategory.Custom -> VaultFilter.Other
}

internal class BrowseSection(val category: VaultFilter, val rows: List<BrowseRow>) {
    val count = rows.sumOf { if (it is BrowseRow.Group) it.group.members.size else 1 }
}

internal class VaultBrowse(
    val shortcuts: List<Record> = emptyList(),
    val sections: List<BrowseSection> = emptyList(),
    val matches: List<Record> = emptyList(),
    val linked: List<Record> = emptyList()
) {
    val empty = shortcuts.isEmpty() && sections.isEmpty() && matches.isEmpty() && linked.isEmpty()
}

internal fun AccountGroups.organize(
    filter: VaultFilter, groupAccounts: Boolean, query: String, matches: (Record,String) -> Boolean
): VaultBrowse {
    val q = query.trim().lowercase()
    val visible = byId.values.filter { filter.accepts(it) && (q.isEmpty() || matches(it,q)) }
    if (q.isNotEmpty()) {
        val (linked,direct) = visible.sortedBy { it.title.lowercase() }.partition {
            byId[it.providerId]?.let { provider -> matches(provider,q) } == true
        }
        return VaultBrowse(matches = direct,linked = linked)
    }
    val shortcuts = when (filter) {
        VaultFilter.All, VaultFilter.Favorites -> visible.filter { it.favorite }.sortedBy { it.title.lowercase() }
        else -> emptyList()
    }
    if (filter == VaultFilter.Favorites) return VaultBrowse(shortcuts)
    val rows = if (groupAccounts) browse(visible)
        else visible.sortedBy { it.title.lowercase() }.map { BrowseRow.Single(it) }
    val sections = rows.groupBy { row ->
        when (row) {
            is BrowseRow.Group -> row.group.members.first().category
            is BrowseRow.Single -> row.item.category
        }
    }.toSortedMap(compareBy { if (it == VaultFilter.Secrets) Int.MAX_VALUE else it.ordinal })
    return VaultBrowse(shortcuts,sections.map { (category,items) -> BrowseSection(category,items) })
}
