package app.priva.vault

// Only used in the unlocked composition. Never put a custom service name in a
// route, saved state, preference or list key. A member UUID anchors each row.
internal class AccountGroup(val service: Service, val members: List<Record>) {
    val key = "group/" + members.first().id
}

private val spaces = Regex("\\s+")
private fun Service.groupKey() = if (id == "custom")
    "custom/" + name.trim().replace(spaces," ").lowercase() else "service/$id"

internal class AccountGroups(records: List<Record>) {
    val byId = records.associateBy { it.id }
    val linkedCounts = records.mapNotNull { it.providerId }.groupingBy { it }.eachCount()
    private val groups = records.filterNot { it.dev }.groupBy { it.service.groupKey() }
        .filterValues { it.size > 1 }
        .mapValues { (_,members) -> AccountGroup(members.first().service,members) }
    private val membership = buildMap {
        for (group in groups.values) for (item in group.members) put(item.id,group)
    }

    fun find(service: Service) = groups[service.groupKey()]
    fun groupOf(id: String) = membership[id]

    // Browse filters select whole services. Partial matches (search and the
    // Favorites tab) always open an individual record and bypass grouping.
    fun browse(records: List<Record>): List<BrowseRow> = buildList {
        for (item in records) {
            val group = membership[item.id]
            if (group == null) add(BrowseRow.Single(item))
            else if (group.members.first().id == item.id) add(BrowseRow.Group(group))
        }
    }.sortedBy { it.title.lowercase() }
}

internal sealed class BrowseRow(val key: String, val title: String) {
    class Single(val item: Record) : BrowseRow(item.id,item.title)
    class Group(val group: AccountGroup) : BrowseRow(group.key,group.service.name)
}

internal fun Record.accountName(provider: Record? = null): String =
    label ?: title.takeUnless { it.equals(service.name,true) }
        ?: identifier.ifBlank { provider?.label ?: provider?.identifier ?: title }

internal fun AccountGroups.sortedMembers(group: AccountGroup) =
    group.members.sortedWith(compareByDescending<Record> { it.favorite }
        .thenBy { it.accountName(byId[it.providerId]).lowercase() }
        .thenBy { it.identifier.lowercase() })
