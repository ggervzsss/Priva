package app.priva.vault

import java.time.Instant
import java.util.UUID

data class Service(val id: String, val name: String, val category: String, val aliases: List<String>) {
    val search = (listOf(name) + aliases).joinToString(" ").lowercase()
}

object Catalog {
    private fun group(category: String, entries: String) = entries.split(", ").map { entry ->
        val parts = entry.split("|")
        val (id, name) = parts.first().split(":")
        Service(id, name, category, parts.drop(1))
    }
    val accounts = group("Accounts and work", "google:Google|Gmail, microsoft:Microsoft account|Outlook|Hotmail|Microsoft, github:GitHub, apple:Apple|iCloud, yahoo:Yahoo, linkedin:LinkedIn, gitlab:GitLab") +
        group("Social and chat", "facebook:Facebook, reddit:Reddit, x:X|Twitter, tiktok:TikTok, instagram:Instagram, telegram:Telegram, whatsapp:WhatsApp, messenger:Messenger, discord:Discord") +
        group("Utilities and internet", "meralco:Meralco, primewater:PrimeWater|Prime Water, converge:Converge, pldt:PLDT, globe:Globe") +
        group("Banking, wallets and credit", "maribank:MariBank|SeaBank, gotyme:GoTyme Bank|Go Tyme, gcash:GCash|G Cash, cimb:CIMB Bank PH, landbank:LANDBANK|Land Bank, billease:BillEase, maya:Maya|PayMaya, bpi:BPI, bdo:BDO, unionbank:UnionBank|Union Bank") +
        group("Shopping and entertainment", "shopee:Shopee, lazada:Lazada, netflix:Netflix, spotify:Spotify")
    val developer = group("APIs and tools", "brevo:Brevo|Sendinblue, google-auth:Google Auth|Google OAuth, geoapify:Geoapify, leaflet:Leaflet, supabase:Supabase, render:Render, vercel:Vercel, tidb:TiDB Cloud, railway:Railway, firebase:Firebase, cloudflare:Cloudflare, aws:AWS|Amazon Web Services, stripe:Stripe")
    val all = (accounts + developer).associateBy { it.id }
    fun custom(name: String) = Service("custom", name, "Custom", emptyList())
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
    val variables: List<Variable> = emptyList()
) {
    override fun toString() = "Record(redacted)"
    val dev get() = type == "developer"
    val service get() = Catalog.all[serviceId] ?: Service(serviceId, serviceName, "Custom", emptyList())
    val summary get() = if (dev) service.name + " / " + environment else label ?: masked()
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
            require(idPattern.matches(id) && (type == "account" || type == "developer"))
            require(serviceId.validText(128) && serviceName.validText(80) && title.validText(100))
            timestamp(createdAt)
            if (updatedAt != createdAt) timestamp(updatedAt)
            if (dev) {
                require(label == null && identifier.isEmpty() && password.isEmpty())
                require(environment.validText(40))
            } else {
                require(environment.isEmpty() && label?.validText(60) != false)
                require(identifier.validText(320) && password.validSecret())
            }
            checkedFields = true
        }
        if (dev) {
            require(variables.size in 1..50)
            require(variables.distinctBy { it.name }.size == variables.size)
            require(variables.all { variablePattern.matches(it.name) && it.value.validSecret() })
        } else require(variables.isEmpty())
    }
    fun similar(other: Record) = type == other.type && serviceId == other.serviceId &&
        (serviceId != "custom" || serviceName.equals(other.serviceName, true)) &&
        if (dev) title.equals(other.title,true) && environment.equals(other.environment,true)
        else identifier.equals(other.identifier,true)

    fun equivalent(other: Record) = copy(createdAt = other.createdAt, updatedAt = other.updatedAt) == other
    fun index() = listOf(service.search, serviceName, title, label.orEmpty(), identifier, environment)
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
        records.forEach { it.validate() }
    }
    fun changed(items: List<Record>) = copy(records = items, revision = revision + 1)
}
data class Backup(val exportedAt: String, val records: List<Record>)
enum class Choice { Add, Skip, Replace, Both }
data class Review(val incoming: Record, val current: Record?, val similar: Record?) {
    val identical = current?.equivalent(incoming) == true
    val default = if (current == null) Choice.Add else Choice.Skip
}
class Merge(val vault: Vault, backup: Backup) {
    private val local = vault.records.associateBy { it.id.lowercase() }
    val rows = backup.records.map { item ->
        val current = local[item.id.lowercase()]
        Review(item, current, if (current == null) vault.records.find { it.similar(item) } else null)
    }
    fun apply(choices: List<Choice>): Vault {
        require(choices.size == rows.size)
        val result = local.toMutableMap()
        rows.zip(choices).forEach { (row, choice) ->
            val r = row.incoming
            when (choice) {
                Choice.Skip -> Unit
                Choice.Add -> { require(row.current == null); result[r.id.lowercase()] = r }
                Choice.Replace -> { require(row.current != null && !row.identical); result[r.id.lowercase()] = r }
                Choice.Both -> {
                    require(row.current != null && !row.identical)
                    val id = UUID.randomUUID().toString()
                    require(id !in result)
                    result[id] = r.copy(id = id)
                }
            }
        }
        return if (choices.all { it == Choice.Skip }) vault else vault.changed(result.values.toList()).also { it.validate() }
    }
}
