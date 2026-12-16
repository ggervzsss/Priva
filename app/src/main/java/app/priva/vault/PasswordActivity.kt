package app.priva.vault

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock.elapsedRealtime
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Fresh Activity, fresh Session. An existing unlocked main window is never
// sufficient authorization for a caller. Process death and rotation fail closed.
class PasswordActivity : SecureActivity() {
    private var operation: PasswordRequest? = null
    private var expires = 0L
    private var completed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        if (savedInstanceState == null) operation = Handoffs.take(this,intent)
        setIntent(Intent())
        super.onCreate(savedInstanceState)
        if (operation == null) { finish(); return }
        expires = elapsedRealtime() + 120_000
        lifecycleScope.launch { delay(120_000); finish() }
    }

    @Composable override fun Screen() {
        operation?.let { request -> PasswordAccess(request,::finish) { choose(request,it) } }
    }

    private fun choose(request: PasswordRequest, item: Record?) {
        session.checkExpiry()
        val vault = session.now.vault ?: return
        if (completed || session.now.busy || isFinishing || !hasWindowFocus() ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) ||
            getSystemService(KeyguardManager::class.java).isDeviceLocked ||
            elapsedRealtime() >= expires || installedPin(request.target.pkg) != request.target.pin) {
            finish()
            return
        }
        val login = request.submitted
        val matches = request.target.matches(vault,request.allowed,login?.user)
        val permitted = if (item == null) login != null && matches.isEmpty() else item in matches
        if (!permitted) {
            finish()
            return
        }
        if (login == null) {
            val result = when {
                request.fields != null -> filled(request.fields,requireNotNull(item))
                Build.VERSION.SDK_INT >= 34 -> CredentialBridge.result(requireNotNull(item))
                else -> return finish()
            }
            complete(result)
        } else {
            fun saved() {
                complete(if (request.fields == null && Build.VERSION.SDK_INT >= 34)
                    CredentialBridge.result(null) else Intent())
            }
            if (item?.password == login.secret) saved()
            else session.save(request.target.saving(login,item),item != null,done = ::saved)
        }
    }

    private fun complete(data: Intent) {
        completed = true
        setResult(RESULT_OK,data)
        finish()
    }

    override fun onStop() {
        super.onStop()
        operation = null
        finish()
    }
}
