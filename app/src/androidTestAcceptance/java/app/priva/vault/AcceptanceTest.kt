package app.priva.vault

import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.SystemClock.elapsedRealtimeNanos
import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

internal const val QA_ID = "app.priva.vault.acceptance"
internal const val TEST_KEY = "only synthetic entries here"
internal const val PORTABLE_KEY = "separate synthetic backup"
internal fun samples(): List<Record> {
    fun account(i: Int, service: String, title: String, label: String) =
        Record(id = "34567890-0000-4123-8000-00000000000$i", serviceId = service,
            title = title, serviceName = title, label = label, favorite = i == 1,
            identifier = "test$i@example.test", password = "sample-$i-ñ",
            createdAt = "2026-12-15T00:00:00Z")
    fun group(i: Int, environment: String) =
        Record(id = "34567890-0000-4123-8000-00000000000$i", type = "developer",
            serviceId = "brevo", serviceName = "Brevo", title = "Checkout", environment = environment,
            createdAt = "2026-12-15T00:00:00Z", favorite = i == 5,
            variables = listOf(Variable("BREVO_API_KEY", "  $environment=你好\"=\n "), Variable("_SECOND","Δ🦉")))
    return listOf(account(1,"google","Google","Personal"), account(2,"google","Google","Work"),
        account(3,"meralco","Meralco","Parents’ house"),account(4,"custom","Lending desk","Local"),
        group(5,"Production"),group(6,"Test"))
}

@RunWith(AndroidJUnit4::class)
class AcceptanceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext.also {
        check(it.packageName == QA_ID) { "Use -PprivaAcceptance with a disposable installation" }
    }
    private val repo = VaultRepository(context,LocalFiles(context))
    private val cache = context.cacheDir

    // Run after #outbound on the previous app version and an in-place QA upgrade.
    @Test fun upgrade() = runBlocking {
        val previous = File(cache,"outgoing.priva.json").readBytes()
        val expected = Vault(samples())
        val vault = File(context.noBackupFilesDir,"vault.v1")
        val bytes = vault.readBytes()
        repo.unlock(TEST_KEY).use {
            assertEquals(expected,it.vault)
            assertArrayEquals(bytes,vault.readBytes())
            assertEquals(expected.records,Crypto().restore(previous,PORTABLE_KEY).records)
            val updated = expected.changed(expected.records.reversed())
            repo.replace(expected,updated,it.key)
        }
        repo.unlock(TEST_KEY).use { assertEquals(expected.records.reversed(),it.vault.records) }
    }

    @Test fun forward() = runBlocking {
        check(!repo.exists())
        val backup = Crypto().restore(File(cache,"incoming.priva.json").readBytes(), PORTABLE_KEY)
        assertEquals(samples(),backup.records)
        repo.create(Vault(backup.records),TEST_KEY).close()
        repo.unlock(TEST_KEY).use {
            assertEquals(samples(),it.vault.records)
            val (name,history) = repo.export(it.vault,it.key,PORTABLE_KEY,"Priva-transfer.priva.json")
            assertEquals(it.vault.revision,history!!.backedUp)
            File(cache,"publication").writeText(name)
            File(cache,"return.priva.json").writeBytes(QaDownloads(context).verifyAndRemove(name,samples()))
        }
    }

    @Test fun outbound() = runBlocking {
        val v = Vault(samples())
        repo.create(v,TEST_KEY).use {
            val c = Crypto()
            val t = utc()
            val first = c.export(v,PORTABLE_KEY,t)
            val second = c.export(v,PORTABLE_KEY,t)
            val a = Json.parse(first)
            val b = Json.parse(second)
            assertNotEquals(a.obj("kdf")["salt"],b.obj("kdf")["salt"])
            assertNotEquals(a.obj("cipher")["nonce"],b.obj("cipher")["nonce"])
            assertNotEquals(a["ciphertext"],b["ciphertext"])
            for (data in listOf(first,second)) assertEquals(Backup(t,v.records),c.restore(data,PORTABLE_KEY))
            File(cache,"outgoing.priva.json").writeBytes(first)
        }
    }

    @Test fun inbound() = runBlocking {
        check(!repo.exists())
        val backup = Crypto().restore(File(cache,"incoming.priva.json").readBytes(),PORTABLE_KEY)
        val original = Vault(samples())
        assertEquals(original.records,backup.records)
        repo.create(Vault(backup.records),TEST_KEY).close()
        repo.unlock(TEST_KEY).use {
            assertEquals(original,it.vault)
            val edited = original.changed(original.records.mapIndexed { i,r ->
                if (i == 0) r.copy(password = "new local test") else r
            })
            repo.replace(original,edited,it.key)
            repeat(2) {
                val plan = Merge(edited,backup)
                assertEquals(5,plan.rows.count { row -> row.identical })
                assertEquals(edited,plan.apply(plan.rows.map { row -> row.default }))
            }
            val plan = Merge(edited,backup)
            val both = plan.apply(List(6) { i -> if (i == 0) Choice.Both else Choice.Skip })
            assertEquals(7,both.records.size)
            assertNotEquals(both.records.first().id,both.records.last().id)
            val explicit = plan.apply(List(6) { i -> if (i == 0) Choice.Replace else Choice.Skip })
            repo.replace(edited,explicit,it.key)
        }
        repo.unlock(TEST_KEY).use { assertEquals(original.records,it.vault.records) }
    }

    @Test fun limits() = runBlocking {
        val rows = List(250) { Record(serviceId="custom",serviceName="Local",title="Synthetic $it",
            identifier="fixture",password="x".repeat(16384)) }
        val v = Vault(rows)
        val size = Payload.bytes(v).size
        assertTrue(size in (MAX_PLAIN-65536)..MAX_PLAIN)
        Log.i("PrivaTiming","bytes=$size heapLimit=" + Runtime.getRuntime().maxMemory())
        repo.create(v,TEST_KEY).use {
            val large = v.changed(v.records + List(5) { Record(serviceId="google",serviceName="Google",
                title="Extra",identifier="fixture",password="y".repeat(16384)) })
            assertTrue(runCatching { repo.replace(v,large,it.key) }.exceptionOrNull() is LimitExceeded)
        }
        repo.unlock(TEST_KEY).use { assertEquals(v,it.vault) }
        repeat(5) { assertTrue(runCatching { repo.unlock("wrong passphrase for testing") }.isFailure) }
        assertTrue(repo.remaining() in 1..30000)
        assertTrue(runCatching { repo.unlock(TEST_KEY) }.isFailure)
    }

    @Test fun afterDelay() = runBlocking {
        assertTrue(repo.exists())
        repo.unlock(TEST_KEY).use { assertEquals(250,it.vault.records.size) }
        assertEquals(0L,repo.remaining())
    }

    @Test fun staleOrDamagedVault() = runBlocking {
        val v = Vault(samples())
        val file = File(context.noBackupFilesDir,"vault.v1")
        repo.create(v,TEST_KEY).use { open ->
            val original = file.readBytes()
            val damaged = original.copyOf(original.size-1)
            file.writeBytes(damaged)
            val next = v.changed(v.records.reversed())
            assertTrue(runCatching { repo.replace(v,next,open.key) }.isFailure)
            assertTrue(runCatching { repo.create(Vault(),TEST_KEY) }.isFailure)
            assertTrue(runCatching { repo.unlock(TEST_KEY) }.isFailure)
            assertArrayEquals(damaged,file.readBytes())
            file.writeBytes(original)
            repo.rotate(open.key,"new synthetic passphrase",v).close()
            assertTrue(runCatching { repo.biometric(open.key.raw) }.isFailure)
            assertTrue(runCatching { repo.replace(v,next,open.key) }.isFailure)
        }
        repo.unlock("new synthetic passphrase").use { assertEquals(v,it.vault) }
    }

    @Test fun attemptWriteFailures() = runBlocking {
        val expected = Vault(samples())
        repo.create(expected,TEST_KEY).close()
        val file = File(context.noBackupFilesDir,"vault.v1")
        val original = file.readBytes()
        val prefs = context.getSharedPreferences("attempts",0)
        var writes = 0
        var rejectAt = 1
        val faulty = object : ContextWrapper(context) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                if (name != "attempts") return super.getSharedPreferences(name,mode)
                return object : SharedPreferences by prefs {
                    override fun edit(): SharedPreferences.Editor {
                        val editor = prefs.edit()
                        return object : SharedPreferences.Editor by editor {
                            override fun clear(): SharedPreferences.Editor {
                                editor.clear()
                                return this
                            }
                            override fun commit() = ++writes != rejectAt && editor.commit()
                        }
                    }
                }
            }
        }
        var checks = 0
        val crypto = Crypto(Kdf { pass,salt ->
            checks++
            assertEquals(1,prefs.getInt("count",0))
            Argon.derive(pass,salt)
        })
        val failing = VaultRepository(faulty,LocalFiles(context),crypto)
        suspend fun blocked() {
            val failure = runCatching { failing.unlock(TEST_KEY).close() }.exceptionOrNull()
            assertTrue(failure is AttemptStorageFailure)
            assertArrayEquals(original,file.readBytes())
        }
        blocked()
        assertEquals(0,checks)
        rejectAt = 3
        blocked()
        assertEquals(1,checks)
        assertEquals(1,prefs.getInt("count",0))
        repo.unlock(TEST_KEY).use { assertEquals(expected,it.vault) }
        assertTrue(prefs.all.isEmpty())
    }

    @Test fun retryClock() = runBlocking {
        repo.create(Vault(),TEST_KEY).close()
        repeat(5) { assertTrue(runCatching { repo.unlock("wrong synthetic passphrase") }.isFailure) }
        val prefs = context.getSharedPreferences("attempts",0)
        assertTrue(prefs.getInt("boot",-1) >= 0)
        // Simulate a wall time advance by expiring just the wall deadline, never change device time.
        assertTrue(prefs.edit().putLong("until",0).commit())
        val reopened = VaultRepository(context,LocalFiles(context))
        assertTrue(reopened.remaining() in 1..30000)
        assertTrue(runCatching { reopened.unlock(TEST_KEY) }.isFailure)
        for (limit in listOf(60000L,120000L,240000L,300000L,300000L)) {
            assertTrue(prefs.edit().putLong("elapsedUntil",0).commit())
            assertTrue(runCatching { reopened.unlock("wrong synthetic passphrase") }.isFailure)
            assertTrue(reopened.remaining() in (limit-5000)..limit)
        }
        assertTrue(prefs.edit().putLong("elapsedUntil",0).commit())
        reopened.unlock(TEST_KEY).close()
        assertEquals(0,reopened.remaining())
        assertTrue(prefs.all.isEmpty())
    }

    @Test fun failedPublication() = runBlocking {
        val v = Vault(samples())
        val rejected = object : BackupFiles by LocalFiles(context) {
            override suspend fun publish(name: String, data: ByteArray, verify: (ByteArray) -> Unit): String {
                verify(data.copyOf(data.size-1))
                error("verification accepted truncated ciphertext")
            }
        }
        repo.create(v,TEST_KEY).use { open ->
            val failing = VaultRepository(context,rejected)
            val failure = runCatching { failing.export(v,open.key,PORTABLE_KEY,"Priva-test.priva.json") }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
        }
        repo.unlock(TEST_KEY).use { assertEquals(v,it.vault) }
    }

    @Test fun timings() = runBlocking {
        val data = List(1000) { i -> Record(serviceId="google",serviceName="Google",title="Account $i",
            identifier="person$i@example.test",password="sample-$i",favorite=i % 4 == 0) }
        var v = Vault(data)
        val n = 50
        val results = listOf("search","save","unlock").associateWith { LongArray(n) }
        repo.create(v,TEST_KEY).close()
        var indexes = data.associate { it.id to it.index() }
        repeat(n) { i ->
            var start = elapsedRealtimeNanos()
            val opened = repo.unlock(TEST_KEY)
            opened.use {
                indexes = it.vault.records.associate { r -> r.id to r.index() }
                results.getValue("unlock")[i] = elapsedRealtimeNanos()-start
                assertEquals(v,it.vault)
                start = elapsedRealtimeNanos()
                val q = "EXAMPLE.TEST".lowercase()
                val hits = v.records.filter { r -> indexes.getValue(r.id).contains(q) }
                    .sortedBy { r -> r.title.lowercase() }.partition { r -> r.favorite }
                results.getValue("search")[i] = elapsedRealtimeNanos()-start
                assertEquals(1000,hits.first.size+hits.second.size)
                start = elapsedRealtimeNanos()
                val next = v.changed(v.records.mapIndexed { j,r -> if (j==i) r.copy(title="Changed $j") else r })
                indexes = next.records.associate { r -> r.id to r.index() }
                repo.replace(v,next,it.key)
                results.getValue("save")[i] = elapsedRealtimeNanos()-start
                v = next
            }
            if (i%10 == 9) Log.i("PrivaTiming","iteration=" + (i+1))
        }
        repo.unlock(TEST_KEY).use { assertEquals(v,it.vault) }
        File(cache,"timings.csv").printWriter().use { out ->
            out.println("api,iteration,search_ns,save_ns,unlock_ns")
            repeat(n) { i -> out.println("${Build.VERSION.SDK_INT},${i+1}," + results.values.joinToString(",") { it[i].toString() }) }
        }
    }
}
