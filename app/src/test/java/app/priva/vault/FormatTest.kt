package app.priva.vault

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class FormatTest {
    private val phrase = "synthetic passphrase 🗝"
    private val fixture = javaClass.getResourceAsStream("/v1.priva.json")!!.readBytes()
    private val crypto = Crypto(Kdf { password, salt ->
        val p = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id).withSalt(salt)
            .withVersion(19).withMemoryAsKB(65536).withIterations(3).withParallelism(4).build()
        val generator = Argon2BytesGenerator()
        generator.init(p)
        ByteArray(32).also { generator.generateBytes(password,it) }
    })
    private val account = Record(serviceId = "x",serviceName = "X",title = "Social",identifier = "demo",
        password = "sample-only",label = "House")
    private fun rejects(block: () -> Unit) { assertThrows(Exception::class.java) { block() } }

    @Test fun linkAnExistingV1AccountAndRecoverMixedVault() {
        val legacy = crypto.restore(fixture,phrase)
        val identity = legacy.records.first()
        val linked = Record(serviceId = "render",serviceName = "Render",title = "Render",
            signIn = SignIn.Provider,providerId = identity.id,notes = "QA only")
        val original = Vault(legacy.records)
        val upgraded = original.changed(original.records + linked)
        crypto.create(phrase).use { key ->
            val v1 = crypto.encrypt(original,key)
            val v2 = crypto.encrypt(upgraded,key)
            assertEquals(original,crypto.decrypt(Json.parse(v1),key))
            assertEquals(upgraded,crypto.decrypt(Json.parse(v2),key))
        }
        val portable = crypto.export(upgraded,phrase,utc())
        val restored = crypto.restore(portable,phrase)
        assertEquals(upgraded.records,restored.records)
        val plan = Merge(original,restored)
        assertEquals(upgraded,plan.apply(plan.rows.map { it.default }))
        assertFalse(portable.decodeToString().contains(identity.id))
    }

    @Test fun portable() {
        val backup = crypto.restore(fixture,phrase)
        assertEquals("  demo=🌧\n ",backup.records.first().password)
        assertEquals(listOf("TEST_B","_A"),backup.records.last().variables.map { it.name })
        assertEquals("e\u0301",backup.records.last().variables.last().value)
        val encoded = List(2) { crypto.export(Vault(backup.records),phrase,backup.exportedAt) }
        val a = Json.parse(encoded[0])
        val b = Json.parse(encoded[1])
        listOf("cipher","kdf","ciphertext").forEach { assertNotEquals(a[it],b[it]) }
        encoded.forEach { assertEquals(backup,crypto.restore(it,phrase)) }
        val out = File("build/test-vectors/writer.priva.json")
        out.parentFile!!.mkdirs()
        out.writeBytes(encoded[0])
        val ct = a.str("ciphertext").bytes64()
        ct[ct.lastIndex] = (ct.last().toInt() xor 1).toByte()
        rejects { crypto.restore(Json.encode(a + ("ciphertext" to ct.base64())),phrase) }
        rejects { crypto.restore(fixture,"totally wrong passphrase") }
    }

    @Test fun beforeDerivation() {
        var calls = 0
        val reject = Crypto(Kdf { _,_ -> calls++; ByteArray(32) })
        val good = Json.parse(fixture)
        val bad = listOf(good + ("unknown" to "demo"),good + ("version" to 2L),
            good + ("kdf" to (good.obj("kdf") + ("memoryKiB" to 1_000_000L))),
            good + ("ciphertext" to "xxx"),good + ("version" to "1"))
        bad.forEach { rejects { reject.restore(Json.encode(it),phrase) } }
        rejects { reject.restore(fixture.copyOf(240),phrase) }
        assertEquals(0,calls)
        assertThrows(NewerFormat::class.java) { reject.restore(Json.encode(good + ("version" to 2)),phrase) }
    }

    @Test fun invalidJson() {
        listOf("""{"a":1,"a":2}""","""{"a":"\uD800"}""","{} {}","""{"a":null}""",
            """{"x":1.0}""","""{"a":{"a":{"a":{"a":{"a":{"a":{"a":{"a":{"a":1}}}}}}}}}""")
            .forEach { rejects { Json.parse(it.toByteArray()) } }
        rejects { Json.parse(byteArrayOf(0xc3.toByte(),0x28)) }
        rejects { ByteArray(MAX_FILE+1).inputStream().bounded() }
        rejects { Vault(listOf(account,account)).validate() }
        rejects { Json.encode(mapOf("a" to "a".repeat(1000)),10) }
    }

    @Test fun vaultContext() {
        val fast = Crypto(Kdf { pass,salt -> java.security.MessageDigest.getInstance("SHA-256").digest(pass+salt) })
        val v = Vault(listOf(account))
        val k = fast.create(phrase)
        val first = Json.parse(fast.encrypt(v,k))
        val second = Json.parse(fast.encrypt(v,k))
        assertNotEquals(first["nonce"],second["nonce"])
        assertEquals(v,fast.decrypt(first,fast.unlock(first,phrase)))
        rejects { fast.unlock(first,"incorrect phrase") }
        rejects { fast.decrypt(first + ("nonce" to second.str("nonce")),k) }
        rejects { fast.restore(Json.encode(first),phrase) }
        val material = k.raw
        k.close()
        assertTrue(material.all { it == 0.toByte() })
        rejects { k.duplicate() }
        rejects { fast.encrypt(v,k) }
        rejects { fast.decrypt(first,k) }
    }

    @Test fun validationIsScopedToImmutableFields() {
        val items = mutableListOf<Variable>()
        val login = account.copy(variables = items)
        val original = Payload.bytes(Vault(listOf(login)))
        assertArrayEquals(original, Payload.bytes(Vault(listOf(login))))
        rejects { login.copy(password = "").validate() }
        rejects { login.copy(createdAt = "invalid").validate() }
        rejects { login.copy(id = "invalid").validate() }
        items.add(Variable("KEY","value"))
        rejects { login.validate() }
        val dev = login.copy(type = "developer",label = null,identifier = "",password = "",environment = "Test")
        dev.validate()
        items.add(Variable("KEY","duplicate"))
        rejects { dev.validate() }
        items.clear()
        rejects { dev.validate() }
        login.validate()
    }

    @Test fun searchValidation() {
        assertEquals(48,Catalog.all.size)
        assertTrue("twitter" in account.index())
        assertFalse(account.password in account.index())
        assertTrue("🗝".repeat(15).phrase())
        assertFalse(" ".repeat(20).phrase())
        rejects { account.copy(password = "").validate() }
        rejects { account.copy(identifier = "X".repeat(321)).validate() }
        rejects { account.copy(label = " ").validate() }
        rejects { account.copy(password = "🗝".repeat(4097)).validate() }
        account.copy(password = "🗝".repeat(4096)).validate()
        val developer = Record(type = "developer",serviceId = "brevo",serviceName = "Brevo",
            title = "Checkout",environment = "Test",variables = listOf(Variable("DEMO","key-value")))
        developer.validate()
        assertFalse("key-value" in developer.index())
        assertTrue("demo" in developer.index())
        rejects { developer.copy(variables = developer.variables + developer.variables).validate() }
        rejects { developer.copy(variables = listOf(Variable("2demo","x"))).validate() }
        rejects { developer.copy(password = "x").validate() }
        assertFalse(developer.similar(developer.copy(environment = "Production")))
    }

    @Test fun conflicts() {
        val v = Vault(listOf(account))
        val remote = account.copy(password = "rotated")
        val plan = Merge(v,Backup(utc(),listOf(remote)))
        assertEquals(Choice.Skip,plan.rows.single().default)
        assertEquals(v,plan.apply(listOf(Choice.Skip)))
        assertEquals(remote,plan.apply(listOf(Choice.Replace)).records.single())
        val both = plan.apply(listOf(Choice.Both))
        assertEquals(2,both.records.distinctBy { it.id }.size)
        val again = Merge(both,Backup(utc(),listOf(account.copy(updatedAt = utc()))))
        assertTrue(again.rows.single().identical)
        assertEquals(both,again.apply(listOf(Choice.Skip)))
    }
}
