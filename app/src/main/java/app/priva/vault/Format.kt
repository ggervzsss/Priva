package app.priva.vault

import com.fasterxml.jackson.core.*
import com.fasterxml.jackson.core.JsonToken.*
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.Base64

const val MAX_PLAIN = 4 * 1024 * 1024
const val MAX_FILE = 8 * 1024 * 1024
class NewerFormat : Exception()
class LimitExceeded : Exception()

fun InputStream.bounded(): ByteArray {
    val bytes = readNBytesCompat(MAX_FILE + 1)
    if (bytes.size > MAX_FILE) throw LimitExceeded()
    return bytes
}
internal fun InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(minOf(32768,limit))
    while (out.size() < limit) {
        val n = read(buf, 0, minOf(buf.size, limit - out.size()))
        if (n < 0) break
        require(n > 0)
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

fun ByteArray.base64(): String = Base64.getEncoder().encodeToString(this)
fun String.bytes64(): ByteArray = Base64.getDecoder().decode(this).also { require(it.base64() == this) }
typealias Obj = Map<String, Any>
fun Obj.str(key: String) = getValue(key) as String
fun Obj.exact(vararg keys: String) = require(this.keys == keys.toSet())
@Suppress("UNCHECKED_CAST")
fun Obj.obj(key: String) = getValue(key) as Obj
@Suppress("UNCHECKED_CAST")
fun Obj.array(key: String) = getValue(key) as List<Obj>

private class LimitedOutput(val max: Int) : ByteArrayOutputStream() {
    override fun write(b: ByteArray, off: Int, len: Int) {
        if (len > max - size()) throw LimitExceeded()
        super.write(b, off, len)
    }
    override fun write(b: Int) {
        if (size() >= max) throw LimitExceeded()
        super.write(b)
    }
    fun wipe() = buf.fill(0)
}

// This schema has no floats, nulls, or arbitrary member names. All keys are ASCII.
// Emitting the validated header in lexical order gives the RFC 8785 encoding.
object Json {
    private val factory = JsonFactory.builder()
        .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
        .disable(JsonFactory.Feature.INTERN_FIELD_NAMES)
        .disable(JsonFactory.Feature.CANONICALIZE_FIELD_NAMES)
        .disable(JsonFactory.Feature.USE_THREAD_LOCAL_FOR_BUFFER_RECYCLING)
        .streamReadConstraints(StreamReadConstraints.builder()
            .maxNestingDepth(8).maxNameLength(32).maxNumberLength(20).maxStringLength(MAX_FILE).build())
        .build()

    private fun read(p: JsonParser, key: String, parent: String, payload: Boolean): Any = when (p.currentToken()) {
        START_OBJECT -> {
            // Restrict the object graph before allocating children. Envelopes never contain arrays.
            if (key.isNotEmpty()) require(!payload && when (key) {
                "wrapper" -> parent == ""
                "kdf", "cipher" -> parent == "" || parent == "wrapper"
                else -> false
            })
            val result = linkedMapOf<String, Any>()
            while (p.nextToken() != END_OBJECT) {
                require(result.size < 16 && p.currentToken() == FIELD_NAME)
                val name = p.currentName()!!
                require(name.isNotEmpty() && p.nextToken() != null && name !in result)
                result[name] = read(p, name, key.ifEmpty { parent }, payload)
            }
            result
        }
        START_ARRAY -> {
            require(payload)
            val cap = when {
                key == "records" && parent.isEmpty() -> 2000
                key == "variables" && parent == "records" -> 50
                else -> error("Unexpected array")
            }
            val result = mutableListOf<Any>()
            while (p.nextToken() != END_ARRAY) {
                require(result.size < cap && p.currentToken() == START_OBJECT)
                result.add(read(p, "", key, payload))
            }
            result
        }
        VALUE_STRING -> p.text.also { require(it.validUnicode()) }
        VALUE_NUMBER_INT -> p.longValue
        VALUE_TRUE, VALUE_FALSE -> p.booleanValue
        else -> error("Invalid member")
    }

    @Suppress("UNCHECKED_CAST")
    fun parse(bytes: ByteArray, payload: Boolean = false): Obj {
        val max = if (payload) MAX_PLAIN else MAX_FILE
        if (bytes.size > max) throw LimitExceeded()
        val chars = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes))
        try {
            return factory.createParser(chars.array(), 0, chars.limit()).use {
                require(it.nextToken() == START_OBJECT)
                val result = read(it, "", "", payload) as Obj
                require(it.nextToken() == null)
                result
            }
        } finally { chars.array().fill('\u0000') }
    }

    private fun write(g: JsonGenerator, v: Any?) {
        when (v) {
            is Map<*, *> -> {
                g.writeStartObject()
                v.entries.sortedBy { it.key as String }.forEach {
                    g.writeFieldName(it.key as String)
                    write(g, it.value)
                }
                g.writeEndObject()
            }
            is List<*> -> {
                g.writeStartArray()
                v.forEach { write(g, it) }
                g.writeEndArray()
            }
            is Boolean -> g.writeBoolean(v)
            is Number -> g.writeNumber(v.toLong())
            is String -> g.writeString(v)
            else -> error("Unexpected type")
        }
    }
    fun encode(fields: Obj, max: Int = MAX_FILE): ByteArray =
        generate(max) { write(it, fields) }

    fun generate(max: Int, block: (JsonGenerator) -> Unit): ByteArray {
        val out = LimitedOutput(max)
        try {
            factory.createGenerator(out).use(block)
            return out.toByteArray()
        } finally { out.wipe() }
    }
}

object Payload {
    private val common = setOf("id","type","serviceId","serviceName","title","favorite","createdAt","updatedAt")
    private fun decode(r: Obj, schema: Long): Record {
        val dev = r.str("type") == "developer"
        val method = if (dev || schema == 1L) SignIn.Password
            else SignIn.entries.single { it.code == r.str("signIn") }
        val extra = when {
            dev -> setOf("environment","variables")
            schema == 1L -> setOf("identifier","password") + (r.keys intersect setOf("label"))
            else -> setOf("identifier","signIn") + (r.keys intersect setOf("label","website","notes")) +
                when (method) {
                    SignIn.Password -> setOf("password")
                    SignIn.Provider -> setOf("providerId")
                    SignIn.Identity -> emptySet()
                }
        }
        val pin = if (schema >= 3L) r["appPin"] as String? else null
        require(r.keys == common + extra + if (pin == null) emptySet() else setOf("appPin"))
        return Record(r.str("id"), r.str("type"), r.str("serviceId"), r.str("serviceName"),
            r.str("title"), r["favorite"] as Boolean, r.str("createdAt"), r.str("updatedAt"),
            r["label"] as String?, if (dev) "" else r.str("identifier"), (r["password"] as String?).orEmpty(),
            if (dev) r.str("environment") else "", if (dev) r.array("variables").map {
                it.exact("name","value")
                Variable(it.str("name"), it.str("value"))
            } else emptyList(),method,r["providerId"] as String?,r["website"] as String?,r["notes"] as String?,pin)
    }

    // Emit fields in lexical order directly, without per-record maps or sorts.
    private fun JsonGenerator.field(name: String, value: String) {
        writeFieldName(name)
        writeString(value)
    }
    private fun JsonGenerator.record(r: Record, schema: Long) {
        writeStartObject()
        r.appPin?.let { field("appPin",it) }
        field("createdAt",r.createdAt)
        if (r.dev) field("environment",r.environment)
        writeFieldName("favorite")
        writeBoolean(r.favorite)
        field("id",r.id)
        if (!r.dev) {
            field("identifier",r.identifier)
            r.label?.let { field("label",it) }
            r.notes?.let { field("notes",it) }
            if (r.signIn == SignIn.Password) field("password",r.password)
            r.providerId?.let { field("providerId",it) }
        }
        field("serviceId",r.serviceId)
        field("serviceName",r.serviceName)
        if (!r.dev && schema >= 2L) field("signIn",r.signIn.code)
        field("title",r.title)
        field("type",r.type)
        field("updatedAt",r.updatedAt)
        if (r.dev) {
            writeFieldName("variables")
            writeStartArray()
            for (variable in r.variables) {
                writeStartObject()
                field("name",variable.name)
                field("value",variable.value)
                writeEndObject()
            }
            writeEndArray()
        }
        r.website?.let { field("website",it) }
        writeEndObject()
    }

    // The backup screen and writer must agree on the minimum reader version.
    internal fun schemaFor(v: Vault) = when {
        v.hasChains() -> 4L
        v.records.any { it.appPin != null } -> 3L
        v.records.any { it.needsV2 } -> 2L
        else -> 1L
    }

    fun bytes(v: Vault, date: String? = null): ByteArray {
        v.validate()
        val schema = schemaFor(v)
        // Reserve the exact increase in ASCII metadata for a future verified export.
        val reserve = if (date == null) maxOf(0, 30 - v.lastExport.orEmpty().length +
            v.revision.toString().length - v.backedUp.toString().length) else 0
        return Json.generate(MAX_PLAIN - reserve) { g ->
            g.writeStartObject()
            if (date == null) {
                g.writeFieldName("backedUp")
                g.writeNumber(v.backedUp)
                g.field("lastExport",v.lastExport.orEmpty())
            } else g.field("exportedAt",timestamp(date))
            g.writeFieldName("records")
            g.writeStartArray()
            for (r in v.records) g.record(r,schema)
            g.writeEndArray()
            if (date == null) {
                g.writeFieldName("revision")
                g.writeNumber(v.revision)
            }
            g.writeFieldName("schemaVersion")
            g.writeNumber(schema)
            g.writeEndObject()
        }
    }

    fun open(bytes: ByteArray, portable: Boolean): Pair<Vault, String?> {
        val o = Json.parse(bytes, payload = true)
        val schema = o["schemaVersion"] as Long
        if (schema > 4) throw NewerFormat()
        require(schema in 1L..4L)
        if (portable) o.exact("schemaVersion","records","exportedAt")
        else o.exact("schemaVersion","records","revision","backedUp","lastExport")
        val records = o.array("records").map { decode(it,schema) }
        val vault = if (portable) Vault(records) else Vault(records, o["revision"] as Long,
            o["backedUp"] as Long, o.str("lastExport").ifEmpty { null }?.let(::timestamp))
        vault.validate()
        require(schema >= 4L || !vault.hasChains())
        return vault to if (portable) timestamp(o.str("exportedAt")) else null
    }
}
