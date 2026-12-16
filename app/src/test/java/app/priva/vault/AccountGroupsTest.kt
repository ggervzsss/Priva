package app.priva.vault

import org.junit.Assert.*
import org.junit.Test

class AccountGroupsTest {
    private fun account(name: String, label: String? = null, service: Service = Catalog.all.getValue("google")) =
        Record(serviceId = service.id,serviceName = service.name,title = service.name,identifier = name,
            password = "synthetic",label = label)

    @Test fun groupingUsesServiceAndKeepsStarredMembers() {
        val work = account("work@example.test","Work").copy(favorite = true)
        val personal = account("test@example.test","Personal").copy(favorite = true)
        val lone = account("test@example.test",service = Catalog.all.getValue("github"))
        val dev = Record(type = "developer",serviceId = "google",serviceName = "Google",title = "Checkout",
            variables = listOf(Variable("KEY","synthetic")),environment = "Test")
        val records = listOf(lone,work,dev,personal)
        Vault(records).validate()
        val index = AccountGroups(records)
        val rows = index.browse(records.filterNot { it.favorite })
        assertEquals(listOf("Checkout","GitHub","Google"),rows.map { it.title })
        assertNull(index.groupOf(dev.id))
        assertNull(index.groupOf(lone.id))
        val group = (rows.last() as BrowseRow.Group).group
        assertEquals(listOf(personal,work),index.sortedMembers(group))
        assertSame(group,index.groupOf(personal.id))
        assertNull(AccountGroups(records - work).groupOf(personal.id))
        assertNull(AccountGroups(records - work + work.copy(serviceId = "apple")).groupOf(personal.id))
    }

    @Test fun customNamesAreNormalizedWithoutCatalogOrAliasCollisions() {
        val a = account("one",service = Catalog.custom("City Desk"))
        val b = account("two",service = Catalog.custom("  city   DESK "))
        val similar = account("three",service = Catalog.custom("City Desks"))
        val spoof = account("four",service = Catalog.custom("Google"))
        val google = account("five")
        val index = AccountGroups(listOf(a,b,similar,spoof,google))
        assertEquals(listOf(a,b),index.find(Catalog.custom("CITY Desk"))!!.members)
        assertNull(index.groupOf(similar.id))
        assertNull(index.groupOf(spoof.id))
        assertNull(index.groupOf(google.id))
    }

    @Test fun linkedServicesBelongToTheirOwnGroupAndCountPerIdentity() {
        val p = account("me@example.test")
        val w = account("office@example.test","Work").copy(signIn = SignIn.Identity,password = "")
        fun render(r: Record) = account("",service = Catalog.all.getValue("render"))
            .copy(signIn = SignIn.Provider,password = "",providerId = r.id)
        val first = render(p)
        val second = render(w)
        val records = listOf(first,p,w,second)
        Vault(records).validate()
        val index = AccountGroups(records)
        assertEquals(listOf(first,second),index.groupOf(first.id)!!.members)
        assertEquals(listOf(p,w),index.groupOf(p.id)!!.members)
        assertEquals(mapOf(p.id to 1,w.id to 1),index.linkedCounts)
        assertEquals(p.identifier,first.accountName(p))
        assertEquals("Work",second.accountName(w))
        assertEquals(listOf("Google","Render"),index.browse(records).map { it.title })
    }

    @Test fun fullVaultDoesNotDuplicateRowsOrLoseMembers() {
        val entries = List(2000) { account("user$it",service = Catalog.custom("Service ${it%100}")) }
        val index = AccountGroups(entries)
        val rows = index.browse(entries)
        assertEquals(100,rows.map { it.key }.distinct().size)
        assertEquals(entries.map { it.id }.toSet(),rows.flatMap { (it as BrowseRow.Group).group.members }.map { it.id }.toSet())
    }
}
