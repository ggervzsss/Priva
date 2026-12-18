package app.priva.vault

import org.junit.Assert.*
import org.junit.Test

class LinkedAccountTest {
    private val work = Record(serviceId = "google",serviceName = "Google",title = "Google",
        label = "Work",identifier = "work@example.test",password = "unsearchable credential")
    private val personal = Record(serviceId = "google",serviceName = "Google",title = "Google",
        label = "Home",identifier = "private@example.test",signIn = SignIn.Identity)
    private val render = Record(serviceId = "render",serviceName = "Render",title = "Render",
        signIn = SignIn.Provider,providerId = work.id,website = "dashboard.render.com",notes = "private note")
    private val vercel = Record(serviceId = "vercel",serviceName = "Vercel",title = "Vercel",
        signIn = SignIn.Provider,providerId = work.id,identifier = "my-handle")
    private val vault = Vault(listOf(render,personal,work,vercel))

    @Test fun canonicalLocalAndPortable() {
        val legacy = Vault(listOf(work))
        assertEquals(1L,Json.parse(Payload.bytes(legacy),true)["schemaVersion"])
        for (date in listOf(null,utc())) {
            val bytes = Payload.bytes(vault,date)
            val data = Json.parse(bytes,true)
            assertEquals(2L,data["schemaVersion"])
            assertArrayEquals(bytes,Json.encode(data))
            assertEquals(vault to date,Payload.open(bytes,date != null))
            assertEquals(1,data.array("records").count { "password" in it })
            assertThrows(IllegalArgumentException::class.java) {
                Payload.open(Json.encode(data + ("schemaVersion" to 1)),date != null)
            }
            assertThrows(NewerFormat::class.java) {
                Payload.open(Json.encode(data + ("schemaVersion" to 5)),date != null)
            }
        }
    }

    @Test fun rejectMalformedAndCrossTypeLinks() {
        val dev = Record(type = "developer",serviceId = "render",serviceName = "Render",title = "API",
            environment = "QA",variables = listOf(Variable("KEY","synthetic")))
        fun reject(vararg rows: Record) = assertThrows(IllegalArgumentException::class.java) {
            Payload.bytes(Vault(rows.toList()))
        }
        reject(render)
        reject(render.copy(providerId = render.id))
        reject(render.copy(providerId = dev.id),dev)
        reject(render.copy(password = "hidden"),work)
        reject(work.copy(providerId = personal.id),personal)
        reject(render.copy(providerId = null))
        reject(personal.copy(identifier = ""))
        reject(personal.copy(password = "hidden"))
        reject(dev.copy(signIn = SignIn.Identity))
        reject(render.copy(providerId = vercel.id),vercel.copy(providerId = render.id))
        reject(render.copy(notes = "x".repeat(2001)),work)
    }

    @Test fun providerIndexAndReassignment() {
        assertEquals(listOf(render,vercel),vault.dependents(work.id))
        fun Vault.hits(term: String): Set<String> {
            val index = indexes()
            return SignInChains(records).matching(term) { r,q -> q in index.getValue(r.id) }
        }
        for (term in listOf("google","gmail","work","work@example.test","render")) assertTrue(render.id in vault.hits(term))
        for (term in listOf(work.password,personal.identifier,render.notes!!)) assertFalse(render.id in vault.hits(term))
        val moved = render.copy(providerId = personal.id)
        assertFalse(render.similar(moved))
        assertTrue(render.similar(render.copy(label = "Client")))
        val next = vault.changed(listOf(moved,personal,work,vercel))
        assertEquals(listOf(vercel),next.dependents(work.id))
        assertFalse(render.id in next.hits(work.identifier))
        assertTrue(render.id in next.hits(personal.identifier))
    }

    @Test fun keepBothRemapsOnlyIncomingLinksInAnyOrder() {
        val changed = work.copy(identifier = "new@example.test")
        val local = Vault(listOf(work,render))
        val backup = listOf(vercel,changed,render)
        for (items in listOf(backup,backup.reversed())) {
            val merge = Merge(local,Backup(utc(),items))
            assertTrue(merge.rows.single { it.incoming == render }.identityChanged)
            val result = merge.apply(merge.rows.map { if (it.current == null) Choice.Add else Choice.Both })
            assertEquals(listOf(render),result.dependents(work.id))
            val copied = result.records.single { it.identifier == changed.identifier }
            assertEquals(2,result.dependents(copied.id).size)
            assertNotEquals(work.id,copied.id)
            assertEquals(result,Payload.open(Payload.bytes(result),false).first)
        }
    }

    @Test fun partialImportNeverSilentlyChangesIdentity() {
        val local = Vault(listOf(work,render))
        val merge = Merge(local,Backup(utc(),listOf(vercel,work.copy(identifier = "other"))))
        for (choice in listOf(Choice.Skip,Choice.Replace)) {
            val choices = listOf(Choice.Add,choice)
            assertNotNull(merge.linkIssue(choices))
            assertThrows(IllegalArgumentException::class.java) { merge.apply(choices) }
        }
        val partial = Merge(Vault(),Backup(utc(),listOf(vercel,work)))
        assertNotNull(partial.linkIssue(listOf(Choice.Add,Choice.Skip)))
        val unchanged = Merge(local,Backup(utc(),listOf(vercel,work.copy(password = "new"))))
        val result = unchanged.apply(listOf(Choice.Add,Choice.Skip))
        assertEquals(listOf(render,vercel),result.dependents(work.id))
    }
}
