package app.priva.vault

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.SystemClock.elapsedRealtime
import android.provider.Settings
import android.util.AtomicFile
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.security.MessageDigest

internal class AttemptStorageFailure : Exception()

// Always called under the repository mutex on Dispatchers.IO. The KTX edit
// helper discards the commit result, which is required before checking a guess.
private fun SharedPreferences.Editor.persistAttemptState() {
    if (!commit()) throw AttemptStorageFailure()
}

class Opened(val vault: Vault, val key: Key) : AutoCloseable {
    override fun close() = key.close()
}

// The observer receives only a boundary name. Failure injection lives in the QA driver.
enum class StorageStep {
    STAGING, SYNCED, AUTHENTICATED, COMMITTED,
    PENDING, WRITTEN, VERIFIED, PUBLISHED
}

class VaultRepository(
    context: Context, private val files: BackupFiles, private val crypto: Crypto = Crypto(),
    private val checkpoint: (StorageStep) -> Unit = {}
) {
    private val biometrics = StrongBiometrics(context)
    private val base = File(context.noBackupFilesDir,"vault.v1")
    private val atomic = AtomicFile(base)
    private val prefs = context.getSharedPreferences("attempts", Context.MODE_PRIVATE)
    companion object {
        private val mutex = Mutex()
        // All vault writers (including PasswordActivity) run in this process.
        // Share only a change counter. Each session must decrypt with its own key.
        @Volatile private var commits = 0L
    }
    @Volatile private var snapshot = commits
    internal val changedElsewhere get() = snapshot != commits
    internal suspend fun refresh(key: Key): Vault = transaction {
        crypto.decrypt(read(),key).also { snapshot = commits }
    }
    fun exists() = base.exists() || File(base.path + ".bak").exists()
    private val boot = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT)
    }.getOrDefault(-1)
    fun remaining(): Long {
        val sameBoot = boot >= 0 && prefs.getInt("boot",-1) == boot
        val left = if (sameBoot) prefs.getLong("elapsedUntil",0) - elapsedRealtime()
            else prefs.getLong("until",0) - System.currentTimeMillis()
        return left.coerceIn(0,300000)
    }
    private fun reserveAttempt() {
        val n = prefs.getInt("count",0).coerceIn(0,8) + 1
        val delay = if (n < 5) 0L else minOf(300000L,30000L shl (n-5))
        prefs.edit().apply {
            putInt("count",n)
            putInt("boot",boot)
            putLong("elapsedUntil",elapsedRealtime()+delay)
            putLong("until",System.currentTimeMillis()+delay)
        }.persistAttemptState()
    }
    private fun read() = atomic.openRead().use { Json.parse(it.bounded()) }
    private suspend fun <T> transaction(block: suspend () -> T): T =
        withContext(Dispatchers.IO) { mutex.withLock { block() } }

    // A successful IO result can be discarded when dispatching back to a locked session.
    private suspend fun opening(block: suspend () -> Opened): Opened {
        var pending: Opened? = null
        return try {
            transaction { block().also { pending = it; snapshot = commits } }
        } catch (t: Throwable) {
            pending?.close()
            throw t
        }
    }

    suspend fun cleanup() = transaction {
        // This is never a committed vault. Serialize cleanup with all writers.
        File(base.path + ".new").delete()
        files.cleanup()
    }
    suspend fun create(v: Vault, pass: String): Opened = opening {
        require(!exists())
        val key = crypto.create(pass)
        try {
            write(v,key)
            Opened(v,key)
        } catch (t: Throwable) { key.close(); throw t }
    }

    suspend fun unlock(pass: String): Opened = opening {
        require(remaining() == 0L)
        val o = read()
        // A process death during derivation must not grant another free guess.
        reserveAttempt()
        val key = crypto.unlock(o,pass)
        try {
            val v = crypto.decrypt(o,key)
            prefs.edit().clear().persistAttemptState()
            Opened(v,key)
        } catch (t: Throwable) { key.close(); throw t }
    }

    suspend fun biometric(raw: ByteArray): Opened = opening {
        val o = read()
        val key = Key(raw.copyOf(), o.obj("wrapper"))
        try { Opened(crypto.decrypt(o,key), key) }
        catch (t: Throwable) { key.close(); throw t }
    }

    suspend fun rotate(old: Key, pass: String, v: Vault): Opened = opening {
        require(crypto.decrypt(read(),old) == v)
        val key = crypto.create(pass)
        try {
            write(v,key,rotating = true)
            Opened(v,key)
        } catch (t: Throwable) { key.close(); throw t }
    }
    suspend fun replace(previous: Vault, v: Vault, key: Key) = transaction {
        require(v.revision == previous.revision+1)
        // Still authenticate the current file under the mutex. Only parse it again
        // if the authenticated representation differs from the canonical writer.
        crypto.decryptPayload(read(),key).useWiped { actual ->
            val same = Payload.bytes(previous).useWiped { MessageDigest.isEqual(actual,it) }
            require(same || Payload.open(actual,false).first == previous)
        }
        write(v,key)
    }

    private suspend fun write(v: Vault, key: Key, rotating: Boolean = false) {
        currentCoroutineContext().ensureActive()
        val digest = MessageDigest.getInstance("SHA-256")
        val (data, expected) = Payload.bytes(v).useWiped {
            crypto.encryptPayload(it,key) to digest.digest(it)
        }
        currentCoroutineContext().ensureActive()
        val out = atomic.startWrite()
        try {
            checkpoint(StorageStep.STAGING)
            out.write(data)
            out.fd.sync()
            checkpoint(StorageStep.SYNCED)
            // Android 13+ AtomicFile stages new contents in a sibling .new file.
            val staged = File(base.path + ".new").inputStream().use { it.bounded() }
            require(staged.contentEquals(data))
            // Authenticate the staged ciphertext and check the exact validated serialization.
            crypto.decryptPayload(Json.parse(staged),key).useWiped {
                require(MessageDigest.isEqual(expected,digest.digest(it)))
            }
            checkpoint(StorageStep.AUTHENTICATED)
            currentCoroutineContext().ensureActive()
            // Retire the old shortcut before the commit point, even if the process
            // dies immediately after rename. Both snapshots have passphrase access.
            if (rotating && biometrics.enabled) biometrics.disable()
            currentCoroutineContext().ensureActive()
            atomic.finishWrite(out)
            snapshot = ++commits
        } catch (t: Throwable) { atomic.failWrite(out); throw t }
        checkpoint(StorageStep.COMMITTED)
        require(atomic.openRead().use { it.bounded() }.contentEquals(data))
    }

    suspend fun restore(uri: Uri, pass: String) = transaction {
        crypto.restore(files.read(uri),pass)
    }
    suspend fun export(v: Vault, key: Key, pass: String, filename: String): Pair<String,Vault?> = transaction {
        require(crypto.decrypt(read(),key) == v)
        val time = utc()
        val data = crypto.export(v,pass,time)
        currentCoroutineContext().ensureActive()
        val name = files.publish(filename,data) { bytes ->
            require(MessageDigest.isEqual(data, bytes))
            require(crypto.restore(bytes,pass) == Backup(time,v.records))
        }
        val recorded = v.copy(lastExport = time, backedUp = v.revision)
        val history = try { write(recorded,key); recorded }
        catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { null }
        name to history
    }
}
