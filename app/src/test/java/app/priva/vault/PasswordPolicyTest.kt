package app.priva.vault

import org.junit.Assert.*
import org.junit.Test

class PasswordPolicyTest {
    private val chrome = "$CHROME/$CHROME_SHA"
    private val native = "app.priva.testlogin/$CHROME_SHA"
    private val origin = "https://login.example.test"
    private val web = Destination.verified(chrome,origin)!!
    private val app = Destination.verified(native,null)!!
    private val login = Submitted("demo@example.test","synthetic")
    private val record = app.saving(login,null).copy(favorite = true,notes = "preserve",label = "Work")

    @Test fun catalogSuggestionsDoNotGrantAccess() {
        assertFalse("custom" in loginSuggestions)
        for ((id,website) in loginSuggestions) {
            val service = Catalog.all.getValue(id)
            val entry = record.copy(serviceId = id,serviceName = service.name,appPin = null)
            val host = requireNotNull(httpsOrigin(website))
            val target = requireNotNull(Destination.verified(chrome,host))
            assertFalse(target.accepts(entry))
            assertTrue(target.accepts(entry.copy(website = website)))
            assertFalse(target.accepts(entry.copy(website = website,signIn = SignIn.Identity,password = "")))
            assertFalse(target.accepts(entry.copy(website = "http://" + host.removePrefix("https://"))))
        }
    }

    @Test fun browserTextInputs() {
        val plain = mapOf("type" to "text","name" to "username","id" to "username-field")
        assertTrue(webUsername(plain,null,listOf("")))
        assertTrue(webUsername(emptyMap(),"Username",emptyList()))
        assertFalse(webUsername(plain,null,listOf("one-time-code")))
        assertFalse(webUsername(plain,null,listOf("off")))
        assertFalse(webUsername(plain + ("type" to "password"),null,emptyList()))
        assertFalse(webUsername(mapOf("name" to "other_username"),"Search",emptyList()))
    }

    @Test fun strictWebIdentity() {
        assertEquals(origin,httpsOrigin("HTTPS://LOGIN.example.test:443/sign-in?next=1"))
        assertEquals(origin,Destination.verified(chrome,"$origin/")!!.name)
        assertNull(Destination.verified(chrome,null))
        assertNull(Destination.verified(native,origin))
        assertNull(Destination.verified(chrome.dropLast(1)+"0",origin))
        assertNull(Destination.verified(chrome,"$origin/account"))
        for (bad in listOf("http://login.example.test","https://login.example.test:8080",
            "https://login.example.test@evil.test","https://evil.test@login.example.test",
            "https://login.example.test.","https://127.0.0.1","https://localhost","https://ex%61mple.test",
            "https://logіn.example.test","https://login.example.test:","https://login.example.test\\@bad.test",
            "login.example.test","https://a..test","https://user:pass@login.example.test")) {
            assertNull(bad,httpsOrigin(bad))
            assertNull(bad,Destination.verified(chrome,bad))
        }
        for (other in listOf("https://example.test","$origin.evil.test","https://www.login.example.test"))
            assertFalse(web.accepts(record.copy(website = other)))
    }

    @Test fun exactScopeAndExplicitUpdate() {
        assertFalse(web.accepts(record))
        val both = record.copy(website = "$origin/login")
        assertTrue(app.accepts(both))
        assertTrue(web.accepts(both))
        assertFalse(app.accepts(web.saving(login,null)))
        assertFalse(app.accepts(record.copy(appPin = native.dropLast(1)+"0")))
        assertFalse(app.accepts(record.copy(appPin = "org.other.app/$CHROME_SHA")))
        val updated = app.saving(Submitted(login.user,"new"),record)
        assertEquals(record,updated.copy(password = login.secret,updatedAt = record.updatedAt))
        assertThrows(IllegalArgumentException::class.java) { app.saving(Submitted("other","new"),record) }
        assertThrows(IllegalArgumentException::class.java) { web.saving(login,record) }
        assertThrows(IllegalArgumentException::class.java) { Submitted("someone\u202E.test","new") }
    }

    @Test fun restrictAccountsAndIgnoreLinkedOrDeveloperItems() {
        val a = web.saving(login,null)
        val b = web.saving(Submitted("person","pass"),null)
        val linked = a.copy(signIn = SignIn.Provider,providerId = record.id,password = "")
        val v = Vault(listOf(record,a,b,linked,a.copy(signIn = SignIn.Identity),a.copy(type = "developer")))
        assertEquals(listOf(a,b),web.matches(v))
        assertEquals(listOf(a),web.matches(v,setOf(login.user)))
        assertEquals(listOf(b),web.matches(v,user = "person"))
        assertTrue(web.matches(v,setOf("other")).isEmpty())
    }

    @Test fun strictEncryptedPayloadExtension() {
        val v = Vault(listOf(record,web.saving(login,null)))
        for (date in listOf(null,utc())) {
            val bytes = Payload.bytes(v,date)
            val o = Json.parse(bytes,true)
            assertEquals(3L,o["schemaVersion"])
            assertArrayEquals(bytes,Json.encode(o))
            assertEquals(v to date,Payload.open(bytes,date != null))
            assertThrows(IllegalArgumentException::class.java) {
                Payload.open(Json.encode(o + ("schemaVersion" to 2)),date != null)
            }
        }
        for (bad in listOf(record.copy(appPin = "test.invalid"),record.copy(appPin = chrome),
            record.copy(signIn = SignIn.Identity,password = "")))
            assertThrows(IllegalArgumentException::class.java) { bad.validate() }
    }
}
