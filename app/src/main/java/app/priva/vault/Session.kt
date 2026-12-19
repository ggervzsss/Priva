package app.priva.vault

import android.app.Activity
import android.app.Application
import android.net.Uri
import android.os.CancellationSignal
import android.os.SystemClock.elapsedRealtime
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

data class Appearance(
    val theme: String = "System", val dynamic: Boolean = false,
    val solid: Boolean = false, val reduced: Boolean = false, val seconds: Int = 120,
    val groupAccounts: Boolean = true
)
enum class Operation(val label: String) {
    Refresh("Updating vault…"), Open("Unlocking Priva…"), BiometricOpen("Unlocking Priva…"),
    Inspect("Opening backup…"), Create("Creating vault…"),
    Verify("Verifying identity…"), Change("Changing passphrase…"), Prompt("Waiting for Android…"),
    Save("Saving changes…"), Delete("Deleting item…"), Merge("Importing backup…"),
    Export("Saving and verifying backup…")
}
internal const val biometricFallback = "Couldn’t verify with biometrics. Use your vault passphrase."

enum class ErrorTarget { Page, Passphrase, Biometrics, BiometricReset }

data class Ui(
    val exists: Boolean,
    val appearance: Appearance,
    val vault: Vault? = null,
    val generation: Long = 0,
    val operation: Operation? = null,
    val error: String? = null,
    val errorTarget: ErrorTarget = ErrorTarget.Page,
    val notice: String? = null,
    val feedback: Feedback? = null,
    val reveal: String? = null,
    val offerBio: Boolean = false,
    val reminder: Boolean = false,
    val incoming: Uri? = null,
    val backup: Backup? = null,
    val restoreNew: Boolean = false,
    val returnId: String? = null,
    val verified: Boolean = false,
    val bioEnabled: Boolean = false
) {
    val busy get() = operation != null
    val unlockPrompt get() = (operation == Operation.Prompt || operation == Operation.BiometricOpen) &&
        exists && vault == null && bioEnabled && incoming == null && notice == null && error == null && reveal == null
    fun issue(target: ErrorTarget) = error?.takeIf { errorTarget == target }
}

class Session internal constructor(app: Application, private val copies: Copies) : AndroidViewModel(app) {
    constructor(app: Application) : this(app,AndroidCopies(app))
    private val repo = VaultRepository(app,LocalFiles(app))
    private val bio: Biometrics = StrongBiometrics(app)
    private val prefs = app.getSharedPreferences("preferences",0)
    private val state = MutableStateFlow(Ui(repo.exists(),Appearance(
        prefs.getString("theme","System")!!, prefs.getBoolean("dynamic",false),
        prefs.getBoolean("solid",false), prefs.getBoolean("reduced",false), prefs.getInt("seconds",120),
        prefs.getBoolean("groupAccounts",true)
    ),bioEnabled = bio.enabled))
    val ui = state.asStateFlow()
    val now get() = state.value
    private var key: Key? = null
    private var task: Job? = null
    private var prompt: CancellationSignal? = null
    internal val biometricPending get() = prompt != null
    private var last = elapsedRealtime()
    private var expiry: Job? = null
    private var verificationTime = 0L
    private var resumeItem: Pair<String,Long>? = null
    var detail: String? = null
    internal var sensitivePage = false
    var picking = false
    private var indexes = emptyMap<String,String>()
    fun matchesOwn(r: Record, q: String) = q.isEmpty() || (indexes[r.id] ?: r.index()).contains(q)
    val warned get() = prefs.getBoolean("warned",false)
    val eligible get() = bio.available
    fun remaining() = repo.remaining()
    init {
        viewModelScope.launch {
            try { repo.cleanup() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                // Pending encrypted exports can be retried on the next start.
                // A MediaStore outage must not prevent local vault access.
            }
        }
        scheduleExpiry()
    }
    private fun scheduleExpiry() {
        expiry?.cancel()
        expiry = viewModelScope.launch {
            while (isActive) {
                // Interaction only moves this deadline later. Recheck at the
                // old deadline instead of polling a stopped vault four times/s.
                delay((last + now.appearance.seconds * 1000L - elapsedRealtime()).coerceAtLeast(1))
                checkExpiry()
            }
        }
    }
    fun interact() { checkExpiry(); last = elapsedRealtime() }
    fun checkExpiry() {
        if (elapsedRealtime()-last >= now.appearance.seconds*1000L) lock()
    }
    // Don't grant extra time on pause, resume or a focus bounce. Android may
    // freeze a stopped process and delay the timer until after the next start.
    internal fun background() {
        if (now.vault == null || now.incoming != null || now.busy || picking) {
            lock()
            return
        }
        checkExpiry()
        if (now.vault == null) return
        hide()
        forgetVerification()
        clearFeedback()
        if (sensitivePage) resetNavigation()
    }

    private fun resetNavigation(vault: Vault? = now.vault) {
        detail = null
        sensitivePage = false
        // Publish the new generation and end any refresh in the same frame.
        // runTask intentionally ignores completions from previous generations.
        state.value = now.copy(vault = vault,operation = null,generation = now.generation + 1,returnId = null)
    }

    internal fun foreground() {
        checkExpiry()
        if (now.vault == null || now.busy || !repo.changedElsewhere) return
        // Another authenticated activity may have saved a password while away.
        // Drop stale drafts before they can overwrite that newer snapshot.
        runTask(Operation.Refresh,"Unlock again to see the latest changes.") {
            try {
                val latest = key!!.duplicate().use { repo.refresh(it) }
                val updated = withContext(Dispatchers.Default) { latest.indexes() }
                checkExpiry()
                if (now.vault != null) {
                    indexes = updated
                    resetNavigation(latest)
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { lock() }
        }
    }

    fun set(a: Appearance) {
        prefs.edit {
            putString("theme",a.theme)
            putBoolean("dynamic",a.dynamic)
            putBoolean("solid",a.solid)
            putBoolean("reduced",a.reduced)
            putInt("seconds",a.seconds)
            putBoolean("groupAccounts",a.groupAccounts)
        }
        val reschedule = a.seconds != now.appearance.seconds
        state.value = now.copy(appearance = a)
        if (reschedule) scheduleExpiry()
    }
    fun lock() {
        last = elapsedRealtime()
        detail?.let { resumeItem = it to last }
        detail = null
        sensitivePage = false
        verificationTime = 0L
        prompt?.cancel()
        prompt = null
        task?.cancel()
        hide()
        indexes = emptyMap()
        key?.close()
        key = null
        state.value = Ui(repo.exists(),now.appearance,generation = now.generation+1,bioEnabled = bio.enabled,
            incoming = if (picking) now.incoming else null)
    }
    override fun onCleared() = lock()
    fun hide() {
        state.value = now.copy(reveal = null)
    }
    fun reveal(name: String) {
        state.value = now.copy(reveal = if (now.reveal == name) null else name)
    }
    internal fun generatorOptions() = GeneratorOptions.load(
        prefs.getInt("generatorLength",PasswordGenerator.DEFAULT),prefs.getString("generatorGroups",null)
    )
    internal fun rememberGenerator(options: GeneratorOptions) {
        prefs.edit {
            putInt("generatorLength",options.length)
            putString("generatorGroups",options.groups.joinToString(",") { it.name })
        }
    }
    fun copy(value: String): Boolean {
        checkExpiry()
        if (key == null) return false
        return try {
            copies.copy(value)
            prefs.edit { putBoolean("warned",true) }
            error(null)
            true
        } catch (_: Exception) {
            error("Couldn’t copy. Try again.")
            false
        }
    }
    fun clearFeedback() { state.value = now.copy(feedback = null) }
    private fun confirm(kind: Confirmation) {
        state.value = now.copy(feedback = Feedback(kind))
    }
    fun error(s: String?, target: ErrorTarget = ErrorTarget.Page) {
        state.value = now.copy(error = s,errorTarget = target,feedback = if (s == null) now.feedback else null)
    }
    internal fun dismissToast(message: ToastMessage) {
        // A timeout or an outgoing close button must not dismiss its replacement.
        if (now.toast != message) return
        when {
            message.error -> error(null)
            message.feedback != null -> clearFeedback()
            else -> state.value = now.copy(notice = null)
        }
    }
    internal fun declineBiometrics() { state.value = now.copy(offerBio = false) }
    fun dismiss() {
        if (now.reminder) prefs.edit { putBoolean("reminded",true) }
        state.value = now.copy(notice = null, reminder = false, offerBio = false, error = null)
    }

    private fun runTask(operation: Operation, message: String, target: ErrorTarget = ErrorTarget.Page,
                        work: suspend () -> Unit) {
        if (now.busy) return
        launchTask(operation,message,target,work)
    }

    // A successful prompt continues directly into authenticated storage.
    // Publishing an idle frame here could recreate the native password input.
    private fun launchTask(operation: Operation, message: String, target: ErrorTarget,
                           work: suspend () -> Unit) {
        val generation = now.generation
        hide()
        state.value = now.copy(operation = operation,error = null,notice = null,feedback = null)
        task = viewModelScope.launch {
            try { work() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (generation == now.generation) error(when (e) {
                    is AttemptStorageFailure -> "Priva couldn’t record this unlock attempt. Check your phone’s storage and try again."
                    is NewerFormat -> if (operation == Operation.Inspect) "Update Priva to open this backup."
                        else "Update Priva to open this vault."
                    is LimitExceeded -> when (operation) {
                        Operation.Inspect -> "This backup is too large. Choose a smaller backup."
                        Operation.Merge -> "The vault would be too large. Import fewer items."
                        Operation.Save -> "The vault would be too large. Reduce the number or size of items."
                        else -> "The vault is too large for this version of Priva."
                    }
                    else -> message
                },target)
            } finally {
                if (generation == now.generation && prompt == null) {
                    state.value = now.copy(operation = null, exists = repo.exists(), bioEnabled = bio.enabled)
                } else if (generation != now.generation && now.vault == null) {
                    // A lock can race a completed first write or passphrase change.
                    state.value = now.copy(exists = repo.exists(), bioEnabled = bio.enabled)
                }
            }
        }
    }
    private fun enter(open: Opened, fresh: Boolean = false) {
        key?.close()
        key = open.key
        indexes = open.vault.indexes()
        val id = resumeItem?.takeIf { elapsedRealtime()-it.second <= 60000 && it.first in indexes }?.first
        resumeItem = null
        state.value = now.copy(vault = open.vault, exists = true, offerBio = fresh && eligible,
            bioEnabled = bio.enabled, returnId = if (now.incoming == null) id else null,
            backup = null, restoreNew = false, verified = false)
        last = elapsedRealtime()
    }
    fun create(pass: String) = runTask(Operation.Create,"Couldn’t create the vault. Check your phone’s storage and try again.") {
        val backup = now.backup
        val records = backup?.records.orEmpty()
        enter(repo.create(Vault(records),pass),true)
        state.value = now.copy(incoming = null, notice = if (backup == null) null else
            "Restored ${itemCount(records.size)}. Check your vault and keep your backup safe.")
    }
    fun unlock(pass: String, verified: (() -> Unit)? = null) =
        runTask(if (verified == null) Operation.Open else Operation.Verify,
            "Check your vault passphrase and try again.",ErrorTarget.Passphrase) {
            val opened = repo.unlock(pass)
            if (verified == null) enter(opened)
            else opened.use {
                require(MessageDigest.isEqual(it.key.raw,key!!.raw))
                verificationTime = elapsedRealtime()
                state.value = now.copy(verified = true)
                verified()
            }
        }
    fun forgetVerification() {
        verificationTime = 0L
        state.value = now.copy(verified = false)
    }
    fun rotate(current: String, next: String, done: () -> Unit) =
        runTask(Operation.Change,"Couldn’t change your vault passphrase. Check your current passphrase and available storage.") {
            repo.unlock(current).use { require(MessageDigest.isEqual(it.key.raw,key!!.raw)) }
            val rotated = key!!.duplicate().use { repo.rotate(it,next,now.vault!!) }
            enter(rotated,true)
            confirm(Confirmation.Passphrase)
            done()
        }
    fun disableBio() {
        runCatching { bio.disable() }
            .onSuccess { if (!bio.enabled) confirm(Confirmation.BioOff) }
            .onFailure { error("Couldn’t turn off biometric unlock. Try again.") }
        state.value = now.copy(bioEnabled = bio.enabled)
    }
    fun enableBiometrics(activity: Activity, phrase: String, done: () -> Unit) =
        runTask(Operation.Verify,"Check your vault passphrase and try again.",ErrorTarget.Passphrase) {
            repo.unlock(phrase).use { require(MessageDigest.isEqual(it.key.raw,key!!.raw)) }
            require(!activity.isDestroyed && !activity.isFinishing)
            done()
            beginPrompt(activity,true,null)
        }
    fun biometric(activity: Activity, enroll: Boolean = false, verified: (() -> Unit)? = null) {
        if (now.busy || (enroll && !now.offerBio)) return
        beginPrompt(activity,enroll,verified)
    }
    private fun beginPrompt(activity: Activity, enroll: Boolean, verified: (() -> Unit)?) {
        val generation = now.generation
        fun failed(result: BiometricResult) {
            when {
                result == BiometricResult.Cancelled -> Unit
                enroll -> error("Couldn’t turn on biometric unlock. Try again in Settings under Security.")
                !bio.enabled -> error("Biometric unlock was reset. Use your vault passphrase, then turn it on again in Settings under Security.",
                    ErrorTarget.BiometricReset)
                result == BiometricResult.LockedOut -> error("Too many biometric attempts. Use your vault passphrase.",
                    ErrorTarget.Biometrics)
                else -> error(biometricFallback,ErrorTarget.Biometrics)
            }
        }
        hide()
        state.value = now.copy(offerBio = false, operation = Operation.Prompt, error = null, feedback = null)
        try {
            prompt = bio.prompt(activity,if (enroll) key!!.raw else null) { result ->
                val raw = (result as? BiometricResult.Success)?.bytes
                if (generation != now.generation) { raw?.fill(0); return@prompt }
                prompt = null
                if (raw == null || enroll) {
                    state.value = now.copy(operation = null,bioEnabled = bio.enabled)
                    if (raw == null) failed(result) else confirm(Confirmation.BioOn)
                    return@prompt
                }
                val operation = when {
                    verified != null -> Operation.Verify
                    activity is MainActivity && now.unlockPrompt -> Operation.BiometricOpen
                    else -> Operation.Open
                }
                launchTask(operation,biometricFallback,ErrorTarget.Biometrics) {
                    val opened = try { repo.biometric(raw) } finally { raw.fill(0) }
                    if (verified == null) enter(opened)
                    else opened.use {
                        require(MessageDigest.isEqual(it.key.raw,key!!.raw))
                        verificationTime = elapsedRealtime()
                        state.value = now.copy(verified = true)
                        verified()
                    }
                }
            }
        } catch (_: Exception) {
            state.value = now.copy(operation = null,bioEnabled = bio.enabled)
            failed(BiometricResult.Unavailable)
        }
    }
    private suspend fun commit(v: Vault) {
        val old = now.vault!!
        if (old == v) return
        if (v.records.size > 2000) throw LimitExceeded()
        val updated = withContext(Dispatchers.Default) { v.indexes() }
        key!!.duplicate().use { repo.replace(old,v,it) }
        indexes = updated
        state.value = now.copy(vault = v,reminder = old.records.isEmpty() && !prefs.getBoolean("reminded",false))
    }
    fun save(item: Record, editing: Boolean, newIdentity: Record? = null, done: () -> Unit) =
        runTask(Operation.Save,"Couldn’t save. Check the fields and device storage, then try again.") {
            val v = now.vault!!
            val previous = v.records.find { it.id == item.id }
            require(editing == (previous != null))
            if (previous != null && v.dependents(item.id).isNotEmpty())
                require(item.canProvide && item.sameService(previous))
            val items = if (editing) v.records.map { if (it.id == item.id) item else it } else v.records + item
            if (newIdentity != null) require(newIdentity.id == item.providerId && newIdentity.signIn == SignIn.Identity)
            commit(v.changed(if (newIdentity == null) items else items + newIdentity))
            confirm(when {
                previous == null -> if (item.dev) Confirmation.GroupSaved else Confirmation.AccountSaved
                previous.favorite == item.favorite -> Confirmation.Updated
                item.favorite -> Confirmation.Pinned
                else -> Confirmation.Unpinned
            })
            done()
        }
    fun delete(id: String,done: () -> Unit) = runTask(Operation.Delete,"Couldn’t delete. Try again.") {
        val v = now.vault!!
        require(v.dependents(id).isEmpty())
        commit(v.changed(v.records.filterNot { it.id == id }))
        detail = null
        confirm(Confirmation.Deleted)
        done()
    }
    fun selected(uri: Uri?, rejected: Boolean = false) {
        picking = false
        resumeItem = null
        state.value = now.copy(incoming = uri, errorTarget = ErrorTarget.Page, error = if (rejected) "Choose one backup file from Downloads on this phone." else null)
    }
    fun cancelImport() {
        state.value = now.copy(incoming = null, backup = null, restoreNew = false, error = null)
    }
    fun inspect(pass: String) = runTask(Operation.Inspect,"Couldn’t open the backup. Check the backup passphrase and file, then try again.") {
        val backup = try { repo.restore(now.incoming!!,pass) }
        catch (e: IllegalStateException) {
            if (e.message == "Use local Downloads") {
                error("Copy the backup to Downloads on this phone, then choose it there.")
                return@runTask
            }
            throw e
        }
        state.value = now.copy(backup = backup)
    }
    fun merge(plan: Merge, choices: List<Choice>) = runTask(Operation.Merge,"Couldn’t import the backup. Check available storage or try importing fewer items.") {
        if (now.vault == null) state.value = now.copy(restoreNew = true)
        else {
            require(plan.vault == now.vault)
            val updated = withContext(Dispatchers.Default) { plan.apply(choices) }
            commit(updated)
            cancelImport()
            state.value = now.copy(notice = importSummary(choices,completed = true))
        }
    }
    fun export(pass: String, filename: String,done: () -> Unit) =
        runTask(Operation.Export,"Couldn’t save and verify this backup. Check storage and try again.") {
            if (!now.verified || elapsedRealtime()-verificationTime > 120000) {
                forgetVerification()
                error("Verify your identity again to export.")
                return@runTask
            }
            forgetVerification()
            val v = now.vault!!
            val (name,history) = key!!.duplicate().use { repo.export(v,it,pass,filename) }
            state.value = now.copy(vault = history ?: v, verified = false,
                notice = if (history == null) "Backup saved and verified. Priva couldn’t update the last backup date."
                else "Saved $name in Downloads/Priva\n" + itemCount(v.records.size) + " verified on " + localTime(history.lastExport!!))
            done()
        }
}

fun localTime(s: String) = java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy 'at' HH:mm")
    .withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.parse(s))

