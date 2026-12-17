package app.priva.vault

import android.app.Activity
import android.content.*
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.os.PersistableBundle
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import javax.crypto.AEADBadTagException
import android.security.keystore.KeyProperties.*
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

fun interface Copies { fun copy(text: String) }
class AndroidCopies(private val context: Context) : Copies {
    override fun copy(text: String) {
        val clip = ClipData.newPlainText("Priva",text)
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE,true)
        }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    }
}

sealed interface BiometricResult {
    class Success(val bytes: ByteArray) : BiometricResult
    data object Cancelled : BiometricResult
    data object LockedOut : BiometricResult
    data object Unavailable : BiometricResult
}

internal fun biometricError(code: Int) = when (code) {
    BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED -> BiometricResult.Cancelled
    BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT,
    BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT -> BiometricResult.LockedOut
    else -> BiometricResult.Unavailable
}

interface Biometrics {
    val available: Boolean
    val enabled: Boolean
    fun disable()
    fun prompt(activity: Activity, keyToWrap: ByteArray?, result: (BiometricResult) -> Unit): CancellationSignal
}
class StrongBiometrics(private val context: Context) : Biometrics {
    private val alias = "priva.biometric.v1"
    private val file = AtomicFile(File(context.noBackupFilesDir,"bio.v1"))
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private val strength = BiometricManager.Authenticators.BIOMETRIC_STRONG
    override val available get() = context.getSystemService(BiometricManager::class.java)
        .canAuthenticate(strength) == BiometricManager.BIOMETRIC_SUCCESS
    override val enabled get() = file.baseFile.exists()
    override fun disable() {
        store().deleteEntry(alias)
        file.delete()
        check(!enabled)
    }
    private fun retireInvalid() {
        // Permanent invalidation, missing alias and a broken wrapper are terminal.
        // Cancellation, lockout and transient provider errors must preserve access.
        file.delete()
        try { store().deleteEntry(alias) }
        catch (_: Exception) {
            // The wrapper is gone. newKey() requires deletion before re-enabling.
        }
    }
    private fun newKey(): SecretKey {
        disable()
        val spec = KeyGenParameterSpec.Builder(alias,PURPOSE_ENCRYPT or PURPOSE_DECRYPT)
            .setKeySize(256).setBlockModes(BLOCK_MODE_GCM).setEncryptionPaddings(ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true).setUserAuthenticationParameters(0,AUTH_BIOMETRIC_STRONG)
            .setInvalidatedByBiometricEnrollment(true).build()
        return KeyGenerator.getInstance(KEY_ALGORITHM_AES,"AndroidKeyStore").run { init(spec); generateKey() }
    }

    override fun prompt(activity: Activity, keyToWrap: ByteArray?, result: (BiometricResult) -> Unit): CancellationSignal {
        val cancel = CancellationSignal()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val encrypted = if (keyToWrap == null) {
            // A wrapper is exactly a 12-byte IV and 48 bytes of sealed key.
            val bytes = file.openRead().use { it.readNBytesCompat(61) }
            if (bytes.size != 60) {
                retireInvalid()
                error("Invalid biometric wrapper")
            }
            bytes
        } else null
        if (encrypted == null) cipher.init(Cipher.ENCRYPT_MODE,newKey())
        else {
            val wrappingKey = store().getKey(alias,null)
            if (wrappingKey == null) {
                retireInvalid()
                error("Missing biometric key")
            }
            try {
                cipher.init(Cipher.DECRYPT_MODE,wrappingKey,GCMParameterSpec(128,encrypted,0,12))
            } catch (invalid: KeyPermanentlyInvalidatedException) {
                retireInvalid()
                throw invalid
            }
        }
        var finished = false
        fun complete(value: BiometricResult) {
            if (cancel.isCanceled || finished) { (value as? BiometricResult.Success)?.bytes?.fill(0); return }
            finished = true
            result(value)
        }
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(if (encrypted == null) "Enable biometric unlock" else "Verify it’s you")
            .setAllowedAuthenticators(strength)
            .setNegativeButton(if (encrypted == null) "Cancel" else "Use passphrase",activity.mainExecutor) { _,_ ->
                complete(BiometricResult.Cancelled)
            }.build()
        prompt.authenticate(BiometricPrompt.CryptoObject(cipher),cancel,activity.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = complete(biometricError(errorCode))
                override fun onAuthenticationSucceeded(auth: BiometricPrompt.AuthenticationResult) {
                    if (cancel.isCanceled || finished) return
                    complete(runCatching {
                        val c = requireNotNull(auth.cryptoObject?.cipher)
                        require(c === cipher)
                        c.updateAAD("priva-biometric-v1".toByteArray())
                        if (encrypted != null) c.doFinal(encrypted,12,48)
                        else {
                            val bytes = c.iv + c.doFinal(requireNotNull(keyToWrap))
                            val output = file.startWrite()
                            try { output.write(bytes); output.fd.sync(); file.finishWrite(output) }
                            catch (t: Throwable) { file.failWrite(output); throw t }
                            check(file.openRead().use { it.readNBytesCompat(61) }.contentEquals(bytes))
                            ByteArray(0)
                        }
                    }.onFailure {
                        if (it is KeyPermanentlyInvalidatedException || it is AEADBadTagException) retireInvalid()
                    }.getOrNull()?.let { BiometricResult.Success(it) } ?: BiometricResult.Unavailable)
                }
            })
        return cancel
    }
}
