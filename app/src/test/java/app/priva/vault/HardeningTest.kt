package app.priva.vault

import org.junit.Assert.*
import org.junit.Test

class HardeningTest {
    @Test fun parserRejectsOversizedPlainAndEscapedFieldNames() {
        for (unit in listOf("a","\\u0061","界")) {
            for (size in listOf(33,65536)) {
                val bytes = """{"${unit.repeat(size)}":1}""".toByteArray()
                assertThrows(Exception::class.java) { Json.parse(bytes) }
            }
        }
    }

    @Test fun envelopeRejectsCollectionsAndRecursiveObjects() {
        for (input in listOf("""{"records":[]}""","""{"":{}}""","""{"variables":[]}""",
            """{"wrapper":{"wrapper":{}}}""","""{"kdf":{"cipher":{}}}""",
            """{"cipher":{"kdf":{}}}""")) {
            assertThrows(Exception::class.java) { Json.parse(input.toByteArray()) }
        }
        for (input in listOf("""{"records":[{"records":[]}]}""","""{"variables":[]}""",
            """{"records":[{"variables":[{"variables":[]}]}]}""","""{"records":[{"kdf":{}}]}""")) {
            assertThrows(Exception::class.java) { Json.parse(input.toByteArray(),payload = true) }
        }
    }

    @Test fun canonicalWriterMatchesV1() {
        val acc = Record(serviceId="custom",serviceName="Demo",title="ß",label="Work",
            identifier="synthetic",password=" Δ=🦉\n")
        val dev = Record(type="developer",serviceId="custom",serviceName="API",title="Test",
            environment="QA",variables=listOf(Variable("_KEY","demo")))
        val v = Vault(listOf(dev,acc),revision = 12,backedUp = 3,lastExport = utc())
        for (date in listOf(null,utc())) {
            val data = Payload.bytes(v,date)
            assertArrayEquals(Json.encode(Json.parse(data,payload=true)),data)
            val decoded = Payload.open(data,date != null)
            assertEquals(if (date == null) v else Vault(v.records),decoded.first)
            assertEquals(date,decoded.second)
        }
    }

    @Test fun historyMustBeConsistent() {
        listOf(Vault(revision = -1), Vault(backedUp = 1,lastExport = utc()),
            Vault(backedUp = 0), Vault(lastExport = utc())).forEach {
            assertThrows(IllegalArgumentException::class.java) { Payload.bytes(it) }
        }
    }

    @Test fun reserveMatchesExactHistoryGrowth() {
        val row = Record(serviceId="custom",serviceName="Sample",title="Sample",identifier="demo",
            createdAt="2026-01-01T00:00:00Z",password="x".repeat(16384))
        val rows = List(250) { row.copy(id=java.util.UUID.randomUUID().toString()) }
        val date = "2000-01-01T00:00:00.000000001Z"
        var original = Vault(rows,revision=1000)
        fun recorded(v: Vault) = v.copy(lastExport=date,backedUp=v.revision)
        fun withExtra(v: Vault, size: Int) = v.copy(records=v.records + row.copy(
            id=java.util.UUID.randomUUID().toString(),password="x".repeat(size)))
        while (MAX_PLAIN - Payload.bytes(recorded(original)).size > 17000) original = withExtra(original,16000)
        val room = MAX_PLAIN - Payload.bytes(recorded(withExtra(original,1))).size + 1
        val exact = withExtra(original,room)
        assertEquals(MAX_PLAIN,Payload.bytes(recorded(exact)).size)
        assertEquals(MAX_PLAIN-32,Payload.bytes(exact).size)
        assertTrue(Payload.bytes(exact,date).size <= MAX_PLAIN)
        assertThrows(LimitExceeded::class.java) { Payload.bytes(withExtra(original,room+1)) }
    }
}
