package app.priva.vault

import org.junit.Assert.*
import org.junit.Test

class VaultBrowseTest {
    private fun login(service: String, starred: Boolean = false) =
        Record(serviceId = service,title = Catalog.all[service]?.name ?: "Custom",favorite = starred,
            serviceName = Catalog.all[service]?.name ?: "Custom",identifier = "demo",password = "synthetic")
    private val first = login("google",true)
    private val second = login("google")
    private val wallet = login("gcash",true)
    private val linked = login("render").copy(signIn = SignIn.Provider,password = "",providerId = first.id)
    private val secret = Record(type = "developer",serviceId = "render",serviceName = "Render",title = "Deploy",
        environment = "Production",variables = listOf(Variable("TOKEN","synthetic")),favorite = true)
    private val records = listOf(first,wallet,second,linked,secret)
    private val index = Vault(records).indexes()
    private fun browse(filter: VaultFilter, group: Boolean = true, query: String = "") =
        AccountGroups(records).organize(filter,group,query) { r,q -> q in index.getValue(r.id) }

    @Test fun completeBrowseIncludesEveryFavoriteAndCountsMembers() {
        val result = browse(VaultFilter.All)
        assertEquals(setOf(first,wallet,secret),result.shortcuts.toSet())
        assertEquals(listOf(VaultFilter.Work,VaultFilter.Banking,VaultFilter.Tools,VaultFilter.Secrets),
            result.sections.map { it.category })
        assertEquals(listOf(2,1,1,1),result.sections.map { it.count })
        val rows = result.sections.flatMap { it.rows }
        assertEquals(records.map { it.id }.sorted(),rows.flatMap {
            when(it) {
                is BrowseRow.Single -> listOf(it.item.id)
                is BrowseRow.Group -> it.group.members.map { member -> member.id }
            }
        }.sorted())
        assertEquals(5,browse(VaultFilter.All,false).sections.sumOf { it.rows.size })
        assertTrue(browse(VaultFilter.Favorites).sections.isEmpty())
        assertEquals(result.shortcuts,browse(VaultFilter.Favorites).shortcuts)
    }

    @Test fun filtersNeverLeakUnrelatedGroups() {
        assertEquals(listOf("GCash"),browse(VaultFilter.Banking).sections.single().rows.map { it.title })
        assertEquals("Render",browse(VaultFilter.Tools).sections.single().rows.single().title)
        assertEquals("Deploy",browse(VaultFilter.Secrets).sections.single().rows.single().title)
        assertEquals(4,browse(VaultFilter.Accounts).sections.sumOf { it.count })
        assertTrue(browse(VaultFilter.Social).empty)
        assertEquals(2,browse(VaultFilter.Work).sections.single().count)
    }

    @Test fun serviceCategoriesUseCatalogIdentityAndRespectEntryKind() {
        for (key in Catalog.all.keys) {
            assertNotEquals(key,VaultFilter.Other,login(key).category)
            assertEquals(VaultFilter.Secrets,secret.copy(serviceId = key).category)
        }
        assertEquals(VaultFilter.Other,login("custom").copy(serviceName = "GCash").category)
        assertEquals(VaultFilter.Other,login("unknown").category)
        val fixed = listOf(VaultFilter.All,VaultFilter.Favorites,VaultFilter.Accounts,VaultFilter.Secrets)
        assertEquals(fixed,VaultFilter.tabs)
        assertTrue(VaultFilter.accountCategories(emptyList()).isEmpty())
        assertEquals(listOf(VaultFilter.Work,VaultFilter.Banking,VaultFilter.Tools),
            VaultFilter.accountCategories(records.reversed()))
        assertTrue(VaultFilter.accountCategories(listOf(secret)).isEmpty())
    }

    @Test fun accountCategoriesStayWithinAccountsWhenContentsChange() {
        val categories = VaultFilter.accountCategories(records)
        for (tab in VaultFilter.tabs) {
            assertEquals(tab,tab.tab)
            assertEquals(tab,tab.resolve(emptyList()))
        }
        for (option in categories) {
            assertEquals(VaultFilter.Accounts,option.tab)
            assertEquals(option,option.resolve(categories))
            assertEquals(VaultFilter.Accounts,option.resolve(categories - option))
            assertEquals(VaultFilter.Accounts,option.resolve(listOf(option)))
        }
    }

    @Test fun searchReturnsIndividualsAndLinkedServicesWithinScope() {
        val result = browse(VaultFilter.All,query = " Gmail ")
        assertEquals(listOf(first,second),result.matches)
        assertEquals(listOf(linked),result.linked)
        assertTrue(result.shortcuts.isEmpty() && result.sections.isEmpty())
        assertEquals(listOf(first),browse(VaultFilter.Favorites,query = "google").matches)
        assertTrue(browse(VaultFilter.Work,query = "google").linked.isEmpty())
        assertEquals(listOf(linked),browse(VaultFilter.Tools,query = "google").linked)
        assertTrue(browse(VaultFilter.All,query = "synthetic").empty)
    }

    @Test fun filtersShareRowsAndKeepGroupingModesSeparate() {
        val groups = AccountGroups(records)
        fun page(filter: VaultFilter, grouped: Boolean = true) =
            groups.organize(filter,grouped,"   ") { _,_ -> error("no search expected") }
        val all = page(VaultFilter.All)
        val work = page(VaultFilter.Work)
        assertSame(all.sections.first(),work.sections.single())
        assertSame(work.sections.single(),page(VaultFilter.Accounts).sections.first())
        assertSame(all.shortcuts,page(VaultFilter.Favorites).shortcuts)
        assertEquals(2,page(VaultFilter.Work,false).sections.single().rows.size)
        assertSame(all,page(VaultFilter.All))
        assertTrue(work.sections.single().rows.single() is BrowseRow.Group)
        val group = groups.groupOf(first.id)!!
        assertSame(groups.sortedMembers(group),groups.sortedMembers(group))
    }

    @Test fun queriesDoNotRetainResultsOrFilterDecisions() {
        val groups = AccountGroups(records)
        for (filter in VaultFilter.entries) {
            val expected = records.filter(filter::accepts).sortedBy { it.title.lowercase() }
            val page = groups.organize(filter,true," test ") { _,q -> q == "test" }
            assertEquals(expected.filter { it.providerId == null },page.matches)
            assertEquals(expected.filter { it.providerId != null },page.linked)
            assertTrue(groups.organize(filter,true," test ") { _,_ -> false }.empty)
        }
    }

    @Test fun replacingRecordsWithSameIdsCannotReusePreviousData() {
        fun page(rows: List<Record>) = AccountGroups(rows).organize(VaultFilter.All,true,"") { _,_ -> false }
        val old = page(records)
        val edited = first.copy(title = "Renamed",favorite = false)
        val current = page(listOf(edited))
        assertTrue(current.shortcuts.isEmpty())
        assertTrue(old.shortcuts.contains(first))
        assertSame(edited,(current.sections.single().rows.single() as BrowseRow.Single).item)
        assertTrue(page(emptyList()).empty)
    }

    @Test fun stableTitleOrderSurvivesGroupsAndCaseTies() {
        val data = listOf(first.copy(title = "z"),second.copy(title = "A"),wallet.copy(title = "a"),
            linked.copy(title = "A"))
        val groups = AccountGroups(data)
        val result = groups.organize(VaultFilter.All,true,"sample") { r,_ -> r.id != first.id }
        assertEquals(data.drop(1),result.matches)
        val rows = groups.organize(VaultFilter.Work,false,"") { _,_ -> false }.sections.single().rows
        assertEquals(listOf("A","z"),rows.map { it.title })
    }
}
