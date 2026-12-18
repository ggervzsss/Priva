package app.priva.vault

// Only used in the unlocked composition. Never put a custom service name in a
// route, saved state, preference or list key. A member UUID anchors each row.
internal class AccountGroup(val service: Service, val members: List<Record>) {
    val key = "group/" + members.first().id
}

private val spaces = Regex("\\s+")
private fun groupKey(id: String, name: String) = if (id == "custom")
    "custom/" + name.trim().replace(spaces," ").lowercase() else "service/$id"

// Compute temporary sort keys once per item, not on every comparison.
// Stable sorting preserves vault order when two titles compare equal.
internal inline fun <T> Iterable<T>.byTitle(title: (T) -> String): List<T> =
    map { title(it).lowercase() to it }.sortedBy { it.first }.map { it.second }

internal class AccountGroups(records: List<Record>) {
    val byId = records.associateBy { it.id }
    val linkedCounts = records.mapNotNull { it.providerId }.groupingBy { it }.eachCount()
    private val groups = records.filterNot { it.dev }.groupBy { groupKey(it.serviceId,it.serviceName) }
        .filterValues { it.size > 1 }
        .mapValues { (_,members) -> AccountGroup(members.first().service,members) }
    private val membership = buildMap {
        for (group in groups.values) for (item in group.members) put(item.id,group)
    }
    private val memberOrder = mutableMapOf<AccountGroup,List<Record>>()
    private val browseIndex = BrowseIndex(this)

    fun find(service: Service) = groups[groupKey(service.id,service.name)]
    fun groupOf(id: String) = membership[id]
    fun organize(filter: VaultFilter, groupAccounts: Boolean, query: String, matches: (Record,String) -> Boolean) =
        browseIndex.organize(filter,groupAccounts,query,matches)

    fun sortedMembers(group: AccountGroup) = memberOrder.getOrPut(group) {
        group.members.sortedWith(compareByDescending<Record> { it.favorite }
            .thenBy { it.accountName(byId[it.providerId]).lowercase() }
            .thenBy { it.identifier.lowercase() })
    }

    fun browse(records: Collection<Record>): List<BrowseRow> = buildList {
        for (item in records) {
            val group = membership[item.id]
            if (group == null) add(BrowseRow.Single(item))
            else if (group.members.first().id == item.id) add(BrowseRow.Group(group))
        }
    }.byTitle { it.title }
}

internal sealed class BrowseRow(val key: String, val title: String) {
    class Single(val item: Record) : BrowseRow(item.id,item.title)
    class Group(val group: AccountGroup) : BrowseRow(group.key,group.service.name)
}

internal fun Record.accountName(provider: Record? = null): String =
    label ?: title.takeUnless { it.equals(service.name,true) }
        ?: identifier.ifBlank { provider?.label ?: provider?.identifier ?: title }
