package app.priva.vault

import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class SignInChainsTest {
    private val root = Record(serviceId = "google",serviceName = "Google",title = "Google",
        identifier = "first@example.test",label = "Studio",password = "mock-secret",notes = "mock-private",
        appPin = "app.priva.testlogin/$CHROME_SHA",website = "https://accounts.google.com")
    private val other = root.copy(id = UUID.randomUUID().toString(),identifier = "second@example.test",label = "Home")
    private fun link(name: String, parent: Record) = Record(serviceId = name.lowercase(),serviceName = name,
        title = name,signIn = SignIn.Provider,providerId = parent.id,website = "https://dashboard.render.com")
    private val github = link("GitHub",root)
    private val render = link("Render",github)
    private val netlify = link("Netlify",github)
    private val leaf = link("Demo",render)
    private val vault = Vault(listOf(leaf,render,netlify,github,root,other))

    @Test fun branchesAndSafeProviderChoices() {
        val graph = SignInChains(vault.records)
        assertEquals(listOf(render,github,root),graph.providers(leaf.id))
        assertEquals(listOf(render,netlify),graph.direct(github.id))
        assertEquals(listOf(github,render,netlify,leaf),graph.descendants(root.id))
        assertEquals(listOf(other),graph.eligible(root.id))
        assertEquals(listOf(root,other),graph.eligible(github.id))
        assertTrue(netlify in graph.eligible(render.id))
        assertThrows(IllegalArgumentException::class.java) {
            vault.changed(vault.records - github + github.copy(providerId = leaf.id)).validate()
        }
    }

    @Test fun searchIsTransitiveScopedAndDoesNotGrantAutofill() {
        val index = vault.indexes()
        val groups = AccountGroups(vault.records)
        fun search(q: String, filter: VaultFilter = VaultFilter.All) =
            groups.organize(filter,true,q) { r,term -> term in index.getValue(r.id) }
        assertEquals(listOf(root),search("Studio").matches)
        assertEquals(setOf(github,render,netlify,leaf),search(root.identifier).linked.toSet())
        assertTrue(render in search("Studio",VaultFilter.Tools).linked)
        assertTrue(search("mock-secret").empty)
        assertTrue(search("mock-private").empty)
        assertTrue(search(other.identifier).linked.isEmpty())
        val chrome = "$CHROME/$CHROME_SHA"
        assertTrue(Destination.verified(chrome,render.website)!!.matches(vault).isEmpty())
        assertEquals(listOf(root,other),Destination.verified(chrome,root.website)!!.matches(vault))
        assertEquals(listOf(root,other),Destination.verified(root.appPin!!,null)!!.matches(vault))
    }

    @Test fun schemaFourOnlyWhenNeededAndRejectDisguisedChains() {
        for (date in listOf(null,utc())) {
            val bytes = Payload.bytes(vault,date)
            assertEquals(vault to date,Payload.open(bytes,date != null))
            val data = Json.parse(bytes,true)
            assertEquals(4L,data["schemaVersion"])
            assertEquals(2,data.array("records").count { "password" in it })
            assertThrows(IllegalArgumentException::class.java) {
                Payload.open(Json.encode(data + ("schemaVersion" to 3)),date != null)
            }
            val previous = Vault(listOf(root,github))
            val old = Payload.bytes(previous,date)
            assertEquals(3L,Json.parse(old,true)["schemaVersion"])
            assertEquals(previous to date,Payload.open(old,date != null))
        }
    }

    @Test fun maximumDepthWithoutRecursiveTraversalOrDuplicatedIndexes() {
        val rows = mutableListOf(root)
        repeat(1999) { rows.add(link("Service",rows.last())) }
        val deep = Vault(rows.reversed())
        val graph = SignInChains(deep.records)
        assertEquals(1999,graph.providers(rows.last().id).size)
        val index = deep.indexes()
        assertEquals(1,index.values.count { root.identifier in it })
        assertEquals(2000,graph.matching(root.identifier) { r,q -> q in index.getValue(r.id) }.size)
        assertEquals(deep,Payload.open(Payload.bytes(deep),false).first)
        rows[1] = rows[1].copy(providerId = rows.last().id)
        assertThrows(IllegalArgumentException::class.java) { Vault(rows).validate() }
    }

    @Test fun mergeRemapsEveryHopAndProtectsSkippedServices() {
        val changed = root.copy(identifier = "changed@example.test")
        val local = Vault(listOf(root,github,render))
        for (items in listOf(listOf(leaf,render,github,changed),listOf(changed,github,render,leaf))) {
            val plan = Merge(local,Backup(utc(),items))
            assertTrue(plan.rows.single { it.incoming == render }.identityChanged)
            val both = plan.rows.map { if (it.current == null) Choice.Add else Choice.Both }
            val result = plan.apply(both)
            val graph = SignInChains(result.records)
            assertEquals(listOf(github,root),graph.providers(render.id))
            val imported = graph.providers(leaf.id)
            assertEquals(changed.identifier,imported.last().identifier)
            assertEquals(3,imported.size)
            assertTrue(imported.none { r -> r.id in local.records.map { it.id } })
            assertNotNull(plan.linkIssue(plan.rows.map { it.default }))
            assertNotNull(plan.linkIssue(plan.rows.map { if (it.incoming == changed) Choice.Replace else Choice.Skip }))
        }
    }

    @Test fun mergeCannotSpliceTwoValidPathsIntoALoopOrSwitchRoots() {
        val switched = github.copy(providerId = other.id)
        val plan = Merge(vault,Backup(utc(),listOf(other,switched,render)))
        assertTrue(plan.rows.single { it.incoming == render }.identityChanged)
        assertNotNull(plan.linkIssue(listOf(Choice.Skip,Choice.Replace,Choice.Skip)))
        val reversed = github.copy(providerId = render.id)
        val direct = render.copy(providerId = root.id)
        val cycle = Merge(vault,Backup(utc(),listOf(root,direct,reversed)))
        assertNotNull(cycle.linkIssue(listOf(Choice.Skip,Choice.Skip,Choice.Replace)))
        assertThrows(IllegalArgumentException::class.java) { cycle.apply(listOf(Choice.Skip,Choice.Skip,Choice.Replace)) }
    }
}
