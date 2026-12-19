package app.priva.vault

internal enum class VaultFilter(val label: String, val title: String = label) {
    All("All","Browse"), Accounts("Accounts"), Secrets("Secrets","Developer secrets"), Favorites("Favorites"),
    Work("Work",ServiceCategory.Work.title), Banking("Banking",ServiceCategory.Banking.title),
    Social("Social",ServiceCategory.Social.title), Utilities("Utilities",ServiceCategory.Utilities.title),
    Shopping("Shopping",ServiceCategory.Shopping.title),
    Education("Education"), Productivity("Productivity",ServiceCategory.Productivity.title),
    Food("Food",ServiceCategory.Food.title), Government("Government",ServiceCategory.Government.title),
    Games("Games"), Tools("Tools",ServiceCategory.Tools.title),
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
internal val Record.category: VaultFilter get() = if (dev) VaultFilter.Secrets else when (Catalog.all[serviceId]?.category ?: ServiceCategory.Custom) {
    ServiceCategory.Work -> VaultFilter.Work
    ServiceCategory.Banking -> VaultFilter.Banking
    ServiceCategory.Social -> VaultFilter.Social
    ServiceCategory.Utilities -> VaultFilter.Utilities
    ServiceCategory.Shopping -> VaultFilter.Shopping
    ServiceCategory.Education -> VaultFilter.Education
    ServiceCategory.Productivity -> VaultFilter.Productivity
    ServiceCategory.Food -> VaultFilter.Food
    ServiceCategory.Government -> VaultFilter.Government
    ServiceCategory.Games -> VaultFilter.Games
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

// One index per unlocked record snapshot. Each layout shares its section and
// row objects across tabs. Never retain queries, search results or callbacks.
internal class BrowseIndex(private val groups: AccountGroups) {
    private val records get() = groups.byId.values
    private val chains by lazy { SignInChains(records) }
    private val alphabetical by lazy { records.byTitle { it.title } }
    private val favorites by lazy { records.filter { it.favorite }.byTitle { it.title } }
    private val grouped by lazy { sections(groups.browse(records)) }
    private val individual by lazy { sections(alphabetical.map { BrowseRow.Single(it) }) }

    private fun sections(rows: List<BrowseRow>): Map<VaultFilter,VaultBrowse> {
        val byCategory = rows.groupBy { row ->
            when (row) {
                is BrowseRow.Group -> row.group.members.first().category
                is BrowseRow.Single -> row.item.category
            }
        }
        val sections = VaultFilter.entries.filterNot { it == VaultFilter.Secrets }
            .plus(VaultFilter.Secrets).mapNotNull { category ->
                byCategory[category]?.let { BrowseSection(category,it) }
            }
        return VaultFilter.entries.associateWith { filter ->
            when (filter) {
                VaultFilter.All -> VaultBrowse(favorites,sections)
                VaultFilter.Favorites -> VaultBrowse(favorites)
                VaultFilter.Accounts -> VaultBrowse(sections = sections.filterNot { it.category == VaultFilter.Secrets })
                else -> VaultBrowse(sections = sections.filter { it.category == filter })
            }
        }
    }

    fun organize(filter: VaultFilter, groupAccounts: Boolean, query: String, matches: (Record,String) -> Boolean): VaultBrowse {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return (if (groupAccounts) grouped else individual).getValue(filter)

        // Every hit is an individual record, even when browsing grouped services.
        val direct = mutableListOf<Record>()
        val linked = mutableListOf<Record>()
        val hits = chains.matching(q,matches)
        for (record in alphabetical) {
            if (!filter.accepts(record) || record.id !in hits) continue
            if (record.providerId in hits) linked.add(record) else direct.add(record)
        }
        return VaultBrowse(matches = direct,linked = linked)
    }
}
