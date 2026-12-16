package app.priva.vault

import java.net.URI

// Release identity from Google's published privileged-browser allowlist.
// Never infer a website from an application name, service logo or username.
internal const val CHROME = "com.android.chrome"
internal const val CHROME_SHA = "F0:FD:6C:5B:41:0F:25:CB:25:C3:B5:33:46:C8:97:2F:AE:30:F8:EE:74:11:DF:91:04:80:AD:6B:2D:60:DB:83"
private val packagePattern = Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")
private val fingerprint = Regex("[A-F0-9]{2}(:[A-F0-9]{2}){31}")
private val labelPattern = Regex("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?")
private val unsafe = Regex("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]")

internal fun validPin(pin: String) = pin.length <= 351 &&
    packagePattern.matches(pin.substringBefore('/')) && fingerprint.matches(pin.substringAfter('/',""))

internal fun httpsOrigin(url: String?): String? {
    if (url == null || url.length !in 1..512 || unsafe.containsMatchIn(url)) return null
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    val host = uri.host?.lowercase() ?: return null
    if (!uri.scheme.equals("https",true) || host.length > 253 || '.' !in host ||
        host.substringAfterLast('.').none { it in 'a'..'z' } ||
        host.split('.').any { !labelPattern.matches(it) } ||
        uri.rawAuthority.lowercase() !in setOf(host,"$host:443")) return null
    return "https://$host"
}

internal fun safeIdentifier(value: String) = value.validText(320) && !unsafe.containsMatchIn(value)

internal class Destination private constructor(val pin: String, val site: String?) {
    val pkg = pin.substringBefore('/')
    val name = site ?: pkg

    companion object {
        fun verified(pin: String, origin: String?): Destination? {
            if (!validPin(pin)) return null
            if (origin == null) return if (pin.substringBefore('/') == CHROME) null else Destination(pin,null)
            if (pin != "$CHROME/$CHROME_SHA") return null
            val canonical = httpsOrigin(origin) ?: return null
            if (origin.lowercase().removeSuffix("/") !in setOf(canonical,"$canonical:443")) return null
            return Destination(pin,canonical)
        }
    }

    fun accepts(r: Record) = !r.dev && r.signIn == SignIn.Password && safeIdentifier(r.identifier) &&
        if (site != null) httpsOrigin(r.website) == site else r.appPin == pin

    fun matches(v: Vault, allowed: Set<String> = emptySet(), user: String? = null) =
        v.records.filter { accepts(it) && (allowed.isEmpty() || it.identifier in allowed) &&
            (user == null || it.identifier == user) }.sortedByDescending { it.favorite }

    fun saving(login: Submitted, previous: Record?): Record {
        if (previous != null) {
            require(accepts(previous) && previous.identifier == login.user)
            return previous.copy(password = login.secret,updatedAt = utc())
        }
        val label = name.removePrefix("https://").take(80)
        return Record(serviceId = "custom", serviceName = label, title = label, website = site,
            appPin = pin.takeIf { site == null },identifier = login.user,password = login.secret)
    }
}

internal class Submitted(val user: String, val secret: String) {
    init { require(safeIdentifier(user) && secret.validSecret()) }
}

// Some Chrome forms use only name/id/placeholder on a plain text input.
// Use exact field labels only inside the already verified web subtree.
internal fun webUsername(attributes: Map<String,String>, hint: String?, hints: List<String>): Boolean {
    if (attributes["type"].orEmpty() !in setOf("","text") ||
        hints.any { it.isNotBlank() && it != "on" }) return false
    return listOf(attributes["name"],attributes["id"],attributes["placeholder"],hint).any {
        it?.trim()?.lowercase() in setOf("username","username-field","user_name","user-name","email","email-address","email address")
    }
}
