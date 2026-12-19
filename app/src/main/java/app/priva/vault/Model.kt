package app.priva.vault

import java.time.Instant
import java.util.UUID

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
    val canProvide get() = type == "account"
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
    fun sameIdentity(other: Record) = canProvide && other.canProvide && sameService(other) && identifier == other.identifier && providerId == other.providerId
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
        records.forEach { it.validate() }
        if (records.any { it.providerId != null }) SignInChains(records)
    }
    fun hasChains(): Boolean {
        val linked = records.filter { it.providerId != null }
        val ids = linked.mapTo(hashSetOf()) { it.id }
        return linked.any { it.providerId in ids }
    }
    fun dependents(id: String) = records.filter { it.providerId == id }
    fun indexes() = records.associate { it.id to it.index() }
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
    private val chains = SignInChains(backup.records)
    val incomingById = chains.byId
    private val positions = backup.records.mapIndexed { i, r -> r.id to i }.toMap()
    // A shared ID is not sufficient. Every upstream account must resolve to
    // the same identity in both snapshots, in provider-first order.
    private val shared = buildSet<String> {
        for (r in chains.ordered) {
            val current = local[r.id.lowercase()] ?: continue
            if (current.id == r.id && current.sameIdentity(r) &&
                (r.providerId == null || r.providerId in this)) add(r.id)
        }
    }
    val rows = backup.records.map { item ->
        val current = local[item.id.lowercase()]
        // Equal service bytes can still point at different identities in the two snapshots.
        val changed = item.providerId != null && current?.providerId == item.providerId &&
            item.providerId !in shared
        Review(item,current,if (current == null) vault.records.find { it.similar(item) } else null,changed)
    }
    // A skipped incoming provider may be substituted only by the same saved identity.
    // Protect local-only services when an import would replace their provider.
    fun linkIssue(choices: List<Choice>): String? {
        require(choices.size == rows.size)
        val replaced = mutableSetOf<String>()
        val redirected = mutableSetOf<String>()
        for (item in chains.ordered) {
            val i = positions.getValue(item.id)
            val choice = choices[i]
            if (choice == Choice.Skip) continue
            val id = item.providerId
            if (id != null && choices[positions.getValue(id)] == Choice.Skip && id !in shared)
                return "Include the sign-in account ${incomingById.getValue(id).title} from the backup or skip ${item.title}."
            if (choice == Choice.Replace) {
                val old = requireNotNull(rows[i].current)
                replaced.add(old.id)
                if (item.id !in shared || id in redirected ||
                    (id != null && choices[positions.getValue(id)] == Choice.Both)) redirected.add(old.id)
            }
        }
        for (r in vault.records) {
            if (r.providerId in redirected && r.id !in replaced)
                return "Replacing this account would change the sign-in details for ${r.title} in Priva. Choose “Keep current” or “Keep both”."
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
