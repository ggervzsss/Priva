package app.priva.vault

// One outgoing sign-in link per account. Traverse from providers to services
// iteratively, even when all 2,000 records belong to a single chain.
internal class SignInChains(records: Collection<Record>) {
    val byId = records.associateBy { it.id }
    private val children = records.filter { it.providerId != null }.groupBy { it.providerId!! }
    val ordered: List<Record> = buildList {
        require(byId.size == records.size)
        addAll(records.filter { it.providerId == null })
        var cursor = 0
        while (cursor < size) {
            val parent = get(cursor++)
            val next = children[parent.id] ?: continue
            require(parent.canProvide)
            addAll(next)
        }
        // A missing provider or a cycle leaves unreachable records.
        require(size == records.size)
    }

    fun direct(id: String) = children[id].orEmpty()

    fun providers(id: String): List<Record> = buildList {
        var next = byId[id]?.providerId
        while (next != null) {
            val account = byId.getValue(next)
            add(account)
            next = account.providerId
        }
    }

    fun descendants(id: String): List<Record> = buildList {
        addAll(direct(id))
        var cursor = 0
        while (cursor < size) addAll(direct(get(cursor++).id))
    }

    fun eligible(exclude: String): List<Record> {
        val blocked = descendants(exclude).mapTo(hashSetOf(exclude)) { it.id }
        return byId.values.filter { it.canProvide && it.id !in blocked }
    }

    // Propagate matches in one pass. Keep one copy of each account's search
    // terms and no persistent query cache, even for very deep paths.
    fun matching(query: String, matches: (Record,String) -> Boolean): Set<String> = buildSet {
        for (r in ordered) {
            if (r.providerId in this || matches(r,query)) add(r.id)
        }
    }
}
