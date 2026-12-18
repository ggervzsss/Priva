package app.priva.vault

import java.time.Instant
import java.util.UUID

enum class ServiceCategory(val title: String) {
    Work("Accounts and work"),
    Banking("Banking, wallets and credit"),
    Social("Social and chat"),
    Utilities("Utilities and internet"),
    Shopping("Shopping and entertainment"),
    Tools("APIs and tools"),
    Custom("Custom")
}

data class Service(val id: String, val name: String, val category: ServiceCategory, val aliases: List<String>) {
    val search = (listOf(name) + aliases).joinToString(" ").lowercase()
}

object Catalog {
    private fun group(category: ServiceCategory, entries: String) = entries.split(", ").map { entry ->
        val parts = entry.split("|")
        val (id, name) = parts.first().split(":")
        Service(id, name, category, parts.drop(1))
    }
    val accounts = group(ServiceCategory.Work, "google:Google|Gmail, microsoft:Microsoft account|Outlook|Hotmail|Microsoft, github:GitHub, apple:Apple|iCloud, yahoo:Yahoo, linkedin:LinkedIn, gitlab:GitLab") +
        group(ServiceCategory.Social, "facebook:Facebook, reddit:Reddit, x:X|Twitter, tiktok:TikTok, instagram:Instagram, telegram:Telegram, whatsapp:WhatsApp, messenger:Messenger, discord:Discord") +
        group(ServiceCategory.Utilities, "meralco:Meralco, primewater:PrimeWater|Prime Water, converge:Converge, pldt:PLDT, globe:Globe") +
        group(ServiceCategory.Banking, "maribank:MariBank|SeaBank, gotyme:GoTyme Bank|Go Tyme, gcash:GCash|G Cash, cimb:CIMB Bank PH, landbank:LANDBANK|Land Bank, billease:BillEase, maya:Maya|PayMaya, bpi:BPI, bdo:BDO, unionbank:UnionBank|Union Bank") +
        group(ServiceCategory.Shopping, "shopee:Shopee, lazada:Lazada, netflix:Netflix, spotify:Spotify")
    val developer = group(ServiceCategory.Tools, "brevo:Brevo|Sendinblue, google-auth:Google Auth|Google OAuth, geoapify:Geoapify, leaflet:Leaflet, supabase:Supabase, render:Render, vercel:Vercel, tidb:TiDB Cloud, railway:Railway, firebase:Firebase, cloudflare:Cloudflare, aws:AWS|Amazon Web Services, stripe:Stripe")
    val all = (accounts + developer).associateBy { it.id }
    val providers = listOf("google","github","apple","microsoft","facebook","discord","gitlab","x").map(all::getValue)
    fun custom(name: String) = Service("custom", name, ServiceCategory.Custom, emptyList())
}

fun String.charsCount() = codePointCount(0, length)
fun String.validText(max: Int) = isNotBlank() && charsCount() <= max && validUnicode()
fun String.validUnicode() = indices.none { i ->
    this[i].isHighSurrogate() && getOrNull(i+1)?.isLowSurrogate() != true ||
        this[i].isLowSurrogate() && getOrNull(i-1)?.isHighSurrogate() != true
}
fun String.validSecret() = validUnicode() && toByteArray().let { b ->
    try { b.size in 1..16384 } finally { b.fill(0) }
}
fun String.phrase() = validText(128) && charsCount() >= 15
fun utc() = Instant.now().toString()
fun timestamp(s: String): String {
    require(s.endsWith('Z') && s.length in 20..30 && s[10] == 'T')
    Instant.parse(s)
    return s
}
val variablePattern = Regex("[a-zA-Z_][a-zA-Z_0-9]{0,127}")
private val idPattern = Regex("[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}", RegexOption.IGNORE_CASE)

data class Variable(val name: String = "", val value: String = "") {
    override fun toString() = "Variable(redacted)"
}
enum class SignIn(val code: String) { Password("password"), Provider("provider"), Identity("identity") }

data class Record(
    val id: String = UUID.randomUUID().toString(),
    val type: String = "account",
    val serviceId: String = "",
    val serviceName: String = "",
    val title: String = "",
    val favorite: Boolean = false,
    val createdAt: String = utc(),
    val updatedAt: String = createdAt,
    val label: String? = null,
    val identifier: String = "",
    val password: String = "",
    val environment: String = "",
    val variables: List<Variable> = emptyList(),
    val signIn: SignIn = SignIn.Password,
    val providerId: String? = null,
    val website: String? = null,
    val notes: String? = null,
    val appPin: String? = null
) {
    override fun toString() = "Record(redacted)"
    val dev get() = type == "developer"
    val service get() = Catalog.all[serviceId] ?: Service(serviceId, serviceName, ServiceCategory.Custom, emptyList())
    val canProvide get() = !dev && signIn != SignIn.Provider
    val needsV2 get() = signIn != SignIn.Password || website != null || notes != null
    val summary get() = if (dev) service.name + " / " + environment else label ?: if (identifier.isEmpty()) "Linked account" else masked()
    private fun masked(): String {
        val at = identifier.lastIndexOf('@')
        val prefix = if (identifier.isEmpty() || at == 0) "" else identifier.take(Character.charCount(identifier.codePointAt(0)))
        return prefix + "•••" + if (at > 0) identifier.substring(at) else ""
    }
    // Scalar fields are immutable. A new or copied record always starts unchecked.
    // Do not cache validation of lists, which can have mutable backing storage.
    @Volatile private var checkedFields = false
    fun validate() {
        if (!checkedFields) {
            if (appPin != null) require(!dev && signIn == SignIn.Password && validPin(appPin) && appPin.substringBefore('/') != CHROME)
            require(idPattern.matches(id) && (type == "account" || type == "developer"))
            require(serviceId.validText(128) && serviceName.validText(80) && title.validText(100))
            timestamp(createdAt)
            if (updatedAt != createdAt) timestamp(updatedAt)
            if (dev) {
                require(label == null && identifier.isEmpty() && password.isEmpty() && !needsV2 && providerId == null)
                require(environment.validText(40))
            } else {
                require(environment.isEmpty() && label?.validText(60) != false)
                require(website?.validText(512) != false && notes?.validText(2000) != false)
                require(identifier.validText(320) || (signIn == SignIn.Provider && identifier.isEmpty()))
                if (signIn == SignIn.Password) require(password.validSecret()) else require(password.isEmpty())
                if (signIn == SignIn.Provider) require(providerId != null && idPattern.matches(providerId) && providerId != id)
                else require(providerId == null)
            }
            checkedFields = true
        }
        if (dev) {
            require(variables.size in 1..50)
            require(variables.distinctBy { it.name }.size == variables.size)
            require(variables.all { variablePattern.matches(it.name) && it.value.validSecret() })
        } else require(variables.isEmpty())
    }
    fun sameService(other: Record) = serviceId == other.serviceId &&
        (serviceId != "custom" || serviceName.trim().equals(other.serviceName.trim(),true))
    fun sameIdentity(other: Record) = canProvide && other.canProvide && sameService(other) && identifier == other.identifier
    fun similar(other: Record) = type == other.type && sameService(other) &&
        if (dev) title.equals(other.title,true) && environment.equals(other.environment,true)
        else providerId == other.providerId && identifier.trim().equals(other.identifier.trim(),true)

    fun equivalent(other: Record) = copy(createdAt = other.createdAt, updatedAt = other.updatedAt) == other
    fun index() = listOf(service.search, serviceName, title, label.orEmpty(), identifier, environment, httpsOrigin(website).orEmpty(), appPin?.substringBefore('/').orEmpty())
        .plus(variables.map { it.name }).joinToString("\n").lowercase()
}

data class Vault(
    val records: List<Record> = emptyList(),
    val revision: Long = 0,
    val backedUp: Long = -1,
    val lastExport: String? = null
) {
    fun validate() {
        require(revision >= 0 && backedUp in -1L..revision && (lastExport == null) == (backedUp == -1L))
        lastExport?.let(::timestamp)
        require(records.size <= 2000 && records.distinctBy { it.id.lowercase() }.size == records.size)
        val byId = records.associateBy { it.id }
        records.forEach { item ->
            item.validate()
            item.providerId?.let { require(byId[it]?.canProvide == true) }
        }
    }
    fun dependents(id: String) = records.filter { it.providerId == id }
    fun indexes(): Map<String,String> {
        val own = records.associate { it.id to it.index() }
        return records.associate { r ->
            val provider = r.providerId?.let(own::get)
            r.id to if (provider == null) own.getValue(r.id) else own.getValue(r.id) + "\n" + provider
        }
    }
    fun changed(items: List<Record>) = copy(records = items, revision = revision + 1)
}
data class Backup(val exportedAt: String, val records: List<Record>)
enum class Choice { Add, Skip, Replace, Both }
data class Review(val incoming: Record, val current: Record?, val similar: Record?, val identityChanged: Boolean = false) {
    val identical = !identityChanged && current?.equivalent(incoming) == true
    val default = if (current == null) Choice.Add else Choice.Skip
}
class Merge(val vault: Vault, backup: Backup) {
    private val local = vault.records.associateBy { it.id.lowercase() }
    val incomingById = backup.records.associateBy { it.id }
    private val positions = backup.records.mapIndexed { i, r -> r.id to i }.toMap()
    val rows = backup.records.map { item ->
        val current = local[item.id.lowercase()]
        // Equal service bytes can still point at different identities in the two snapshots.
        val changed = item.providerId != null && current?.providerId == item.providerId &&
            local[item.providerId.lowercase()]?.sameIdentity(incomingById.getValue(item.providerId)) != true
        Review(item,current,if (current == null) vault.records.find { it.similar(item) } else null,changed)
    }
    // A skipped incoming provider may be substituted only by the same saved identity.
    // Protect local-only services when an import would replace their provider.
    fun linkIssue(choices: List<Choice>): String? {
        val replaced = mutableSetOf<String>()
        rows.forEachIndexed { i, row ->
            if (choices[i] == Choice.Replace) replaced.add(row.current!!.id)
            if (choices[i] != Choice.Skip) row.incoming.providerId?.let { id ->
                val p = positions.getValue(id)
                if (choices[p] == Choice.Skip) {
                    val provider = rows[p]
                    val current = provider.current
                    if (current == null || current.id != id || !current.sameIdentity(provider.incoming))
                        return "Include the saved identity for ${row.incoming.title} or skip that service."
                }
            }
        }
        for (r in vault.records) {
            val id = r.providerId ?: continue
            if (id !in replaced || r.id in replaced) continue
            val next = incomingById[id]
            if (next == null || !next.sameIdentity(local.getValue(id.lowercase())))
                return "Replacing this identity would change how ${r.title} signs in. Keep the current identity or keep both."
        }
        return null
    }

    fun apply(choices: List<Choice>): Vault {
        require(choices.size == rows.size)
        require(linkIssue(choices) == null)
        val result = local.toMutableMap()
        // Resolve all new IDs before adding any service, regardless of file order.
        val copies = rows.indices.filter { choices[it] == Choice.Both }
            .associate { rows[it].incoming.id to UUID.randomUUID().toString() }
        rows.zip(choices).forEach { (row, choice) ->
            val original = row.incoming
            val r = copies[original.providerId]?.let { original.copy(providerId = it) } ?: original
            when (choice) {
                Choice.Skip -> Unit
                Choice.Add -> { require(row.current == null); result[r.id.lowercase()] = r }
                Choice.Replace -> { require(row.current != null && !row.identical); result[r.id.lowercase()] = r }
                Choice.Both -> {
                    require(row.current != null && !row.identical)
                    val id = copies.getValue(r.id)
                    require(id !in result && id !in incomingById)
                    result[id] = r.copy(id = id)
                }
            }
        }
        return if (choices.all { it == Choice.Skip }) vault else vault.changed(result.values.toList()).also { it.validate() }
    }
}
