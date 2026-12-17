package app.priva.vault

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.provider.MediaStore
import android.provider.MediaStore.MediaColumns.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.util.UUID

private const val NEW_KEY = "rotated synthetic phrase"
internal fun qaName() = "Priva-qa-${UUID.randomUUID()}.priva.json"

// Keep a second view of both published and pending rows, independent of cleanup's filter.
internal class QaDownloads(context: Context) {
    private val resolver = context.contentResolver
    private val root = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    init { check(context.packageName == QA_ID) }
    data class Row(val uri: Uri, val name: String, val pending: Boolean)
    fun rows(): List<Row> {
        val args = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, "$OWNER_PACKAGE_NAME=? AND $RELATIVE_PATH=?")
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,arrayOf(QA_ID,"Download/Priva/"))
        }
        return requireNotNull(resolver.query(root,arrayOf("_id",DISPLAY_NAME,IS_PENDING),args,null)).use {
            buildList {
                while (it.moveToNext()) add(Row(Uri.withAppendedPath(root,it.getLong(0).toString()),
                    it.getString(1),it.getInt(2) == 1))
            }
        }
    }
    fun verifyAndRemove(name: String, records: List<Record>): ByteArray {
        val row = rows().single { it.name == name && !it.pending }
        val data = requireNotNull(resolver.openInputStream(row.uri)).use { it.bounded() }
        assertEquals(records,Crypto().restore(data,PORTABLE_KEY).records)
        assertEquals(1,resolver.delete(row.uri,null,null))
        return data
    }
}

@RunWith(AndroidJUnit4::class)
class RecoveryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext.also {
        check(it.packageName == QA_ID)
    }
    private val downloads = QaDownloads(context)
    private fun repository(hook: (StorageStep) -> Unit = {}) =
        VaultRepository(context,LocalFiles(context,hook),checkpoint = hook)
    private val repo = repository()
    private val marker = File(context.cacheDir,"boundary")
    private val stage = File(context.noBackupFilesDir,"vault.v1.new")
    private val initial = Vault(samples())
    private val args get() = InstrumentationRegistry.getArguments()
    private val op get() = requireNotNull(args.getString("operation"))
    private val boundary get() = StorageStep.valueOf(requireNotNull(args.getString("stage")))
    private fun merged(): Vault {
        val rows = samples().mapIndexed { i,r -> if (i == 0) r.copy(password = "replacement") else r }
        val plan = Merge(initial,Backup(utc(),rows))
        return plan.apply(listOf(Choice.Replace) + List(5) { Choice.Skip })
    }

    // Executed only by the two-process QA driver. There is no command receiver in the app.
    @Test fun interruptUnlock(): Unit = runBlocking {
        repo.create(initial,TEST_KEY).close()
        repeat(4) { assertTrue(runCatching { repo.unlock("incorrect test passphrase") }.isFailure) }
        val interrupted = Crypto(Kdf { _,_ ->
            marker.writeText("checking")
            Process.killProcess(Process.myPid())
            error("Process termination failed")
        })
        VaultRepository(context,LocalFiles(context),interrupted).unlock(TEST_KEY).close()
        fail("Derivation never reached")
    }

    @Test fun recoverUnlock(): Unit = runBlocking {
        assertEquals("checking",marker.readText())
        assertEquals(5,context.getSharedPreferences("attempts",0).getInt("count",0))
        assertTrue(repo.remaining() in 1..30000)
        assertTrue(runCatching { repo.unlock(TEST_KEY) }.isFailure)
        kotlinx.coroutines.delay(repo.remaining()+100)
        repo.unlock(TEST_KEY).use { assertEquals(initial,it.vault) }
        assertTrue(context.getSharedPreferences("attempts",0).all.isEmpty())
        marker.delete()
    }

    @Test fun interrupt(): Unit = runBlocking {
        check(!repo.exists() && !marker.exists() && downloads.rows().isEmpty())
        val name = qaName()
        val subject = repository {
            if (it == boundary) {
                marker.writeText("$op/$it\n$name")
                Process.killProcess(Process.myPid())
                error("Process termination failed")
            }
        }
        if (op == "create") subject.create(initial,TEST_KEY).close()
        else repo.create(initial,TEST_KEY).use {
            when (op) {
                "merge" -> subject.replace(initial,merged(),it.key)
                "rotate" -> subject.rotate(it.key,NEW_KEY,initial).close()
                "export" -> subject.export(initial,it.key,PORTABLE_KEY,name)
                else -> error("Unknown operation")
            }
        }
        fail("Checkpoint never reached")
    }

    @Test fun recover(): Unit = runBlocking {
        val lines = marker.readLines()
        assertEquals("$op/$boundary",lines.first())
        val committed = boundary == StorageStep.COMMITTED
        val published = boundary == StorageStep.PUBLISHED
        if (op == "export") {
            assertEquals(!published,downloads.rows().single().pending)
        } else assertEquals(!committed,stage.exists())
        repo.cleanup()
        repo.cleanup()
        assertFalse(stage.exists())
        if (published) downloads.verifyAndRemove(lines.last(),initial.records)
        assertTrue(downloads.rows().isEmpty())
        if (op == "create" && !committed) {
            assertFalse(repo.exists())
            repo.create(initial,TEST_KEY).close()
        }
        val changedKey = op == "rotate" && committed
        repo.unlock(if (changedKey) NEW_KEY else TEST_KEY).use {
            assertEquals(if (op == "merge" && committed) merged() else initial,it.vault)
        }
        if (op == "rotate") {
            assertTrue(runCatching { repo.unlock(if (changedKey) TEST_KEY else NEW_KEY).close() }.isFailure)
        }
        marker.delete()
    }

    @Test fun rollback(): Unit = runBlocking {
        val updated = merged()
        repo.create(initial,TEST_KEY).use { opened ->
            for (step in listOf(StorageStep.STAGING,StorageStep.SYNCED,StorageStep.AUTHENTICATED)) {
                val subject = repository {
                    if (step == it) when (step) {
                        StorageStep.STAGING -> throw IOException("Simulated storage exhaustion")
                        StorageStep.SYNCED -> stage.writeBytes(byteArrayOf(0))
                        else -> throw CancellationException("Cancelled before commit")
                    }
                }
                val failure = runCatching { subject.replace(initial,updated,opened.key) }.exceptionOrNull()
                when (step) {
                    StorageStep.STAGING -> assertTrue(failure is IOException)
                    StorageStep.SYNCED -> assertTrue(failure is IllegalArgumentException)
                    else -> assertTrue(failure is CancellationException)
                }
                assertFalse(stage.exists())
                repo.unlock(TEST_KEY).use { assertEquals(initial,it.vault) }
            }
            repo.replace(initial,updated,opened.key)
        }
        repo.unlock(TEST_KEY).use { assertEquals(updated,it.vault) }
    }

    @Test fun publicationFailures(): Unit = runBlocking {
        check(downloads.rows().isEmpty())
        repo.create(initial,TEST_KEY).use { opened ->
            val name = qaName()
            for (step in listOf(StorageStep.PENDING,StorageStep.WRITTEN,StorageStep.VERIFIED)) {
                val subject = repository {
                    if (it == step) {
                        assertTrue(downloads.rows().single().pending)
                        if (step == StorageStep.WRITTEN) throw IOException("Simulated storage exhaustion")
                        throw CancellationException("Cancelled before publication")
                    }
                }
                val failure = runCatching { subject.export(initial,opened.key,PORTABLE_KEY,name) }.exceptionOrNull()
                if (step == StorageStep.WRITTEN) assertTrue(failure is IOException)
                else assertTrue(failure is CancellationException)
                assertTrue(downloads.rows().isEmpty())
            }
            val brokenHistory = repository { if (it == StorageStep.STAGING) throw IOException("No space") }
            val (first,history) = brokenHistory.export(initial,opened.key,PORTABLE_KEY,name)
            assertNull(history)
            repo.unlock(TEST_KEY).use { assertEquals(initial,it.vault) }
            val (second,recorded) = repo.export(initial,opened.key,PORTABLE_KEY,name)
            assertNotEquals(first,second)
            assertEquals(initial.revision,recorded!!.backedUp)
            repo.cleanup()
            assertEquals(2,downloads.rows().size)
            downloads.verifyAndRemove(first,initial.records)
            downloads.verifyAndRemove(second,initial.records)
            repo.unlock(TEST_KEY).use { assertEquals(recorded,it.vault) }
        }
    }
}
