package app.priva.vault

import android.content.Context
import android.content.Intent
import android.os.CancellationSignal
import android.os.OutcomeReceiver
import androidx.annotation.RequiresApi
import androidx.credentials.*
import androidx.credentials.exceptions.*
import androidx.credentials.provider.*

@RequiresApi(34)
internal object CredentialBridge {
    private const val BROWSERS = """{"apps":[{"type":"android","info":{"package_name":"$CHROME","signatures":[{"build":"release","cert_fingerprint_sha256":"$CHROME_SHA"}]}}]}"""

    fun verify(context: Context, info: CallingAppInfo): Destination {
        val pin = info.signingInfo.pin(info.packageName)
        require(context.installedPin(info.packageName) == pin)
        return requireNotNull(Destination.verified(pin,info.getOrigin(BROWSERS)))
    }

    fun read(context: Context, intent: Intent, create: Boolean): PasswordRequest {
        if (create) {
            val request = requireNotNull(PendingIntentHandler.retrieveProviderCreateCredentialRequest(intent))
            val target = verify(context,request.callingAppInfo)
            val login = request.callingRequest as CreatePasswordRequest
            return PasswordRequest(target,Submitted(login.id,login.password))
        }
        val request = requireNotNull(PendingIntentHandler.retrieveProviderGetCredentialRequest(intent))
        val target = verify(context,request.callingAppInfo)
        val password = request.credentialOptions.filterIsInstance<GetPasswordOption>().single()
        return PasswordRequest(target,allowed = password.allowedUserIds)
    }

    fun result(record: Record?) = Intent().apply {
        if (record == null) PendingIntentHandler.setCreateCredentialResponse(this,CreatePasswordResponse())
        else PendingIntentHandler.setGetCredentialResponse(this,
            GetCredentialResponse(PasswordCredential(record.identifier,record.password)))
    }
}

@RequiresApi(34)
class PrivaCredentials : CredentialProviderService() {
    // A single locked entry. No persistent index or auto-select, even for one account.
    override fun onBeginGetCredentialRequest(request: BeginGetCredentialRequest, cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginGetCredentialResponse, GetCredentialException>) {
        val response = runCatching {
            val option = request.beginGetCredentialOptions.filterIsInstance<BeginGetPasswordOption>().single()
            val caller = request.callingAppInfo?.let { CredentialBridge.verify(this,it) }
            val entry = PasswordCredentialEntry(this,"Unlock Priva",Handoffs.credential(this,false,caller),option)
            BeginGetCredentialResponse(credentialEntries = listOf(entry))
        }.getOrElse { BeginGetCredentialResponse() }
        if (!cancellationSignal.isCanceled) callback.onResult(response)
    }

    override fun onBeginCreateCredentialRequest(request: BeginCreateCredentialRequest, cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginCreateCredentialResponse, CreateCredentialException>) {
        val response = runCatching {
            require(request is BeginCreatePasswordCredentialRequest)
            val caller = request.callingAppInfo?.let { CredentialBridge.verify(this,it) }
            BeginCreateCredentialResponse(listOf(CreateEntry("Priva vault",Handoffs.credential(this,true,caller))))
        }.getOrElse { BeginCreateCredentialResponse() }
        if (!cancellationSignal.isCanceled) callback.onResult(response)
    }

    override fun onClearCredentialStateRequest(request: ProviderClearCredentialStateRequest,
        cancellationSignal: CancellationSignal, callback: OutcomeReceiver<Void?,ClearCredentialException>) {
        // No persistent sign-in or auto-select state.
        if (!cancellationSignal.isCanceled) callback.onResult(null)
    }
}
