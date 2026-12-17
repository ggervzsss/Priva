package app.priva.vault

import org.junit.Assert.*
import org.junit.Test

class PasswordGeneratorTest {
    @Test fun allCharacterCombinationsAndLengths() {
        assertEquals(20,PasswordGenerator.DEFAULT)
        val pool = Alphabet.entries.joinToString("") { it.characters }
        assertEquals(pool.length,pool.toSet().size)
        for (mask in 1 until (1 shl Alphabet.entries.size)) {
            val chosen = Alphabet.entries.filter { mask and (1 shl it.ordinal) != 0 }.toSet()
            for (size in 16..64) {
                val password = PasswordGenerator.generate(size,chosen)
                assertEquals(size,password.length)
                assertTrue(password.all { it in pool })
                for (group in Alphabet.entries)
                    assertEquals(group in chosen,password.any { it in group.characters })
            }
        }
    }

    @Test fun restoreOnlyValidUtilitySettings() {
        val expected = GeneratorOptions(24,setOf(Alphabet.Upper,Alphabet.Digits))
        assertEquals(expected,GeneratorOptions.load(24,"Digits,Upper"))
        for (groups in listOf(null,"","Unknown","Upper,Unknown")) {
            assertEquals(GeneratorOptions(),GeneratorOptions.load(24,groups))
        }
        for (length in listOf(15,65)) assertEquals(GeneratorOptions(),GeneratorOptions.load(length,"Lower"))
    }

    @Test fun invalidOptionsFailClosed() {
        assertThrows(IllegalArgumentException::class.java) { PasswordGenerator.generate(20,emptySet()) }
        for (size in listOf(-1,0,15,65,Int.MAX_VALUE))
            assertThrows(IllegalArgumentException::class.java) { PasswordGenerator.generate(size,Alphabet.entries.toSet()) }
    }
}
