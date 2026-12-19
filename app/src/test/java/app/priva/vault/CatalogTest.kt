package app.priva.vault

import org.junit.Assert.*
import org.junit.Test

class CatalogTest {
    private val sections = mapOf(
        VaultFilter.Education to listOf("classroom","pup-sis","teams"),
        VaultFilter.Productivity to listOf("zoom","expo","figma","netlify","docker"),
        VaultFilter.Food to listOf("mcdonalds","jollibee"),
        VaultFilter.Government to listOf("iskolar","nbi"),
        VaultFilter.Games to listOf("genshin","wuthering","clash","cod","roblox","ely")
    )

    private fun account(id: String) = Catalog.all.getValue(id).let {
        Record(serviceId = it.id,serviceName = it.name,title = it.name,identifier = "demo",password = "synthetic")
    }

    @Test fun uniqueCatalogAndAliases() {
        val entries = Catalog.accounts + Catalog.developer
        assertEquals(67,entries.size)
        assertEquals(entries.size,Catalog.all.size)
        assertFalse("custom" in Catalog.all)
        for (service in entries) {
            assertNotNull(service.id,service.artwork)
            for (term in service.aliases + service.name) {
                assertEquals(term,service,entries.single { it.named(term.lowercase()) })
                assertTrue(term.lowercase() in account(service.id).index())
            }
        }
        assertNull(Catalog.custom("McDo").artwork)
        assertFalse(account("mcdonalds").sameService(account("mcdonalds").copy(serviceId = "custom")))
    }

    @Test fun allNewSectionsGroupAccountsButNeverSecrets() {
        val records = sections.values.flatten().map(::account) + account("docker").copy(identifier = "second") +
            Record(type = "developer",serviceId = "docker",serviceName = "Docker",title = "Deployment",
                environment = "Test",variables = listOf(Variable("TOKEN","synthetic")))
        Vault(records).validate()
        val groups = AccountGroups(records)
        assertEquals(sections.keys.toList(),VaultFilter.accountCategories(records))
        for ((filter,ids) in sections) {
            val section = groups.organize(filter,true,"") { _,_ -> false }.sections.single()
            assertEquals(filter,section.category)
            assertEquals(ids.size,section.rows.size)
            assertEquals(ids.size + (if ("docker" in ids) 1 else 0),section.count)
            ids.forEach { assertTrue(filter.accepts(account(it))) }
        }
        assertEquals(2,groups.find(Catalog.all.getValue("docker"))!!.members.size)
        assertEquals(VaultFilter.Secrets,records.last().category)
    }

    @Test fun searchableHostsDoNotBindAutofill() {
        for (id in sections.values.flatten()) {
            val record = account(id)
            val origin = requireNotNull(httpsOrigin(record.service.website))
            val host = origin.removePrefix("https://")
            assertTrue(record.service.named(host))
            assertTrue(host in record.index())
            assertNull(record.website)
            assertNull(record.appPin)
            assertFalse(Destination.verified("$CHROME/$CHROME_SHA",origin)!!.accepts(record))
        }
        assertEquals("https://sis1.pup.edu.ph/student/",loginSuggestions["pup-sis"])
        assertEquals("https://iskolar.laguna.gov.ph/login",loginSuggestions["iskolar"])
        assertEquals("https://clearance.nbi.gov.ph",loginSuggestions["nbi"])
        for (id in listOf("classroom","teams","docker","cod","mcdonalds","jollibee"))
            assertNull(loginSuggestions[id])
    }

    @Test fun cloudinarySharesArtworkButKeepsLoginsAndSecretsSeparate() {
        val login = account("cloudinary")
        val secret = Record(type = "developer",serviceId = "cloudinary",serviceName = "Cloudinary",
            title = "Media",environment = "Test",variables = listOf(Variable("CLOUDINARY_URL","synthetic")))
        Vault(listOf(login,secret)).validate()
        assertSame(login.service,secret.service)
        assertEquals(R.drawable.service_cloudinary,login.service.artwork)
        assertEquals(VaultFilter.Tools,login.category)
        assertTrue(VaultFilter.Accounts.accepts(login))
        assertFalse(VaultFilter.Accounts.accepts(secret))
        assertTrue(VaultFilter.Secrets.accepts(secret))
        assertFalse(VaultFilter.Secrets.accepts(login))
        assertFalse(login.similar(secret))
        assertTrue("cloudinary_url" in secret.index())
        assertFalse("synthetic" in secret.index())
        assertEquals("https://console.cloudinary.com/users/login",loginSuggestions["cloudinary"])
        assertTrue(login.service.named("console.cloudinary.com"))
        assertNull(login.website)
        assertNull(secret.website)
    }

    @Test fun linkedClassroomRemainsSeparateFromGoogle() {
        val google = account("google")
        val linked = account("classroom").copy(signIn = SignIn.Provider,password = "",providerId = google.id)
        val vault = Vault(listOf(google,linked))
        vault.validate()
        assertFalse(google.sameService(linked))
        assertEquals(listOf(linked),vault.dependents(google.id))
        assertEquals(VaultFilter.Education,linked.category)
        val index = vault.indexes()
        val hits = AccountGroups(vault.records).organize(VaultFilter.Education,true,"gmail") { r,q -> q in index.getValue(r.id) }
        assertEquals(listOf(linked),hits.linked)
    }
}
