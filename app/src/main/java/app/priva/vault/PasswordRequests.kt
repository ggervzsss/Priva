package app.priva.vault

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.SigningInfo
import android.os.Handler
import android.os.Looper
import android.os.SystemClock.elapsedRealtime
import android.view.autofill.AutofillId
import java.security.MessageDigest
import java.util.UUID

internal fun SigningInfo.pin(pkg: String): String {
    // No fallback to historical or user-supplied signatures.
    val cert = apkContentsSigners.single().toByteArray()
    val digest = MessageDigest.getInstance("SHA-256").digest(cert)
    return pkg + "/" + digest.joinToString(":") { "%02X".format(it) }
}

internal fun Context.installedPin(pkg: String): String? = runCatching {
    require(pkg != packageName)
    packageManager.getPackageInfo(pkg,
        PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
    ).signingInfo!!.pin(pkg)
}.getOrNull()

internal class LoginFields(val user: AutofillId?, val password: AutofillId)
internal class PasswordRequest(
    val target: Destination, val submitted: Submitted? = null, val fields: LoginFields? = null,
    val allowed: Set<String> = emptySet()
)

// Only the framework gets a one-use capability. Form values never travel in
// our pending intent. Losing this process invalidates outstanding requests.
internal object Handoffs {
    private const val LIFE = 120_000L
    private class Ticket(val request: PasswordRequest?, val create: Boolean, val caller: Destination?) {
        val until = elapsedRealtime() + LIFE
    }
    private val tickets = linkedMapOf<String,Ticket>()
    private val main = Handler(Looper.getMainLooper())

    fun form(context: Context, request: PasswordRequest) =
        issue(context,Ticket(request,false,null),PendingIntent.FLAG_IMMUTABLE)

    // Only Credential Manager needs mutable extras to deliver the final OS request.
    fun credential(context: Context, create: Boolean, caller: Destination?) =
        issue(context,Ticket(null,create,caller),PendingIntent.FLAG_MUTABLE)

    @Synchronized private fun issue(context: Context, ticket: Ticket, mode: Int): PendingIntent {
        val token = UUID.randomUUID().toString()
        if (tickets.size >= 32) tickets.remove(tickets.keys.first())
        tickets[token] = ticket
        main.postDelayed({ synchronized(this) { tickets.remove(token) } },LIFE)
        val intent = Intent(context,PasswordActivity::class.java).setAction(token)
        return PendingIntent.getActivity(context,token.hashCode(),intent,PendingIntent.FLAG_ONE_SHOT or mode)
    }

    fun take(context: Context, intent: Intent): PasswordRequest? = runCatching {
        val ticket = synchronized(this) { tickets.remove(intent.action) } ?: return null
        require(elapsedRealtime() < ticket.until)
        val request = ticket.request ?: if (android.os.Build.VERSION.SDK_INT >= 34)
            CredentialBridge.read(context,intent,ticket.create) else return null
        ticket.caller?.let { require(it.pin == request.target.pin && it.site == request.target.site) }
        require(context.installedPin(request.target.pkg) == request.target.pin)
        request
    }.getOrNull()
}
