package app.priva.vault

import com.lambdapioneer.argon2kt.*
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

fun interface Kdf { fun derive(password: ByteArray, salt: ByteArray): ByteArray }

object Argon : Kdf {
    private val engine by lazy { Argon2Kt() }
    @Synchronized override fun derive(password: ByteArray, salt: ByteArray): ByteArray {
        val result = engine.hash(Argon2Mode.ARGON2_ID, password, salt, 3, 65536, 4, 32, Argon2Version.V13)
        return try { result.rawHashAsByteArray() } finally {
            for (buf in listOf(result.rawHash, result.encodedOutput)) {
                buf.clear()
                while (buf.hasRemaining()) buf.put(0.toByte())
            }
        }
    }
}
inline fun <T> ByteArray.useWiped(block: (ByteArray) -> T): T =
    try { block(this) } finally { fill(0) }

class Key(private val material: ByteArray, val wrapper: Obj) : AutoCloseable {
    init { require(material.size == 32) }
    private var closed = false
    val raw: ByteArray get() {
        check(!closed)
        return material
    }
    override fun close() {
        closed = true
        material.fill(0)
    }
    fun duplicate() = Key(raw.copyOf(), wrapper)
}

class Crypto(private val kdf: Kdf = Argon, private val random: SecureRandom = SecureRandom()) {
    private fun random(n: Int) = ByteArray(n).also(random::nextBytes)
    private fun header(format: String) = mapOf(
        "format" to format, "version" to 1L,
        "cipher" to mapOf("name" to "AES-256-GCM", "nonce" to random(12).base64()),
        "kdf" to mapOf("name" to "argon2id", "version" to 19L, "memoryKiB" to 65536L,
            "iterations" to 3L, "parallelism" to 4L, "salt" to random(16).base64())
    )

    private fun derive(h: Obj, phrase: String): ByteArray {
        val params = h.obj("kdf")
        require(phrase.phrase() && params - "salt" == mapOf("name" to "argon2id","version" to 19L,
            "memoryKiB" to 65536L, "iterations" to 3L, "parallelism" to 4L))
        val salt = params.str("salt").also { require(it.length == 24) }.bytes64()
        require(salt.size == 16)
        return phrase.toByteArray().useWiped { kdf.derive(it, salt) }
    }

    private fun checkHeader(h: Obj, format: String) {
        require(h["format"] == format)
        if ((h["version"] as Long) > 1L) throw NewerFormat()
        require(h["version"] == 1L)
        h.exact("format","version","kdf","cipher","ciphertext")
        val c = h.obj("cipher")
        c.exact("name","nonce")
        require(c["name"] == "AES-256-GCM" && c.str("nonce").length == 16 && c.str("nonce").bytes64().size == 12)
    }

    private fun crypt(mode: Int, key: ByteArray, aad: Obj, nonce: ByteArray, data: ByteArray): ByteArray {
        require(nonce.size == 12 && key.size == 32)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(Json.encode(aad))
        return cipher.doFinal(data)
    }

    private fun seal(h: Obj, pass: String, data: ByteArray): Obj {
        val encrypted = derive(h, pass).useWiped {
            crypt(Cipher.ENCRYPT_MODE, it, h, h.obj("cipher").str("nonce").bytes64(), data)
        }
        return h + ("ciphertext" to encrypted.base64())
    }

    private fun open(h: Obj, format: String, pass: String): ByteArray {
        checkHeader(h, format)
        val encoded = h.str("ciphertext")
        require(encoded.length <= if (format == "priva-wrap") 64 else 4*((MAX_PLAIN+18)/3))
        val content = encoded.bytes64()
        require(if (format == "priva-wrap") content.size == 48 else content.size in 16..MAX_PLAIN+16)
        return derive(h, pass).useWiped {
            crypt(Cipher.DECRYPT_MODE, it, h - "ciphertext", h.obj("cipher").str("nonce").bytes64(), content)
        }
    }

    fun export(v: Vault, pass: String, date: String): ByteArray = Payload.bytes(v,date).useWiped {
        Json.encode(seal(header("priva-backup"), pass, it))
    }
    fun restore(bytes: ByteArray, pass: String): Backup =
        open(Json.parse(bytes), "priva-backup", pass).useWiped {
            val (v,date) = Payload.open(it,true)
            Backup(date!!,v.records)
        }
    fun create(pass: String): Key {
        val raw = random(32)
        return try { Key(raw, seal(header("priva-wrap"), pass, raw)) }
        catch (t: Throwable) { raw.fill(0); throw t }
    }
    fun unlock(envelope: Obj, pass: String): Key {
        val wrapper = envelope.obj("wrapper")
        return Key(open(wrapper, "priva-wrap", pass), wrapper)
    }
    fun encrypt(v: Vault, key: Key): ByteArray = Payload.bytes(v).useWiped { encryptPayload(it,key) }

    internal fun encryptPayload(plain: ByteArray, key: Key): ByteArray {
        // A fresh independent 96-bit nonce per write. The wrapper is also bound to the data tag.
        val nonce = random(12)
        val h = mapOf("format" to "priva-vault", "version" to 1L, "wrapper" to key.wrapper, "nonce" to nonce.base64())
        val data = crypt(Cipher.ENCRYPT_MODE,key.raw,h,nonce,plain)
        return Json.encode(h + ("ciphertext" to data.base64()))
    }
    fun decrypt(o: Obj, key: Key): Vault =
        decryptPayload(o,key).useWiped { Payload.open(it,false).first }

    internal fun decryptPayload(o: Obj, key: Key): ByteArray {
        o.exact("format","version","wrapper","nonce","ciphertext")
        require(o["format"] == "priva-vault" && o["version"] == 1L && o.obj("wrapper") == key.wrapper)
        val nonce = o.str("nonce").also { require(it.length == 16) }.bytes64()
        val encoded = o.str("ciphertext")
        require(encoded.length <= 4*((MAX_PLAIN+18)/3))
        val data = encoded.bytes64()
        require(data.size in 16..MAX_PLAIN+16)
        return crypt(Cipher.DECRYPT_MODE, key.raw, o - "ciphertext", nonce, data)
    }
}
