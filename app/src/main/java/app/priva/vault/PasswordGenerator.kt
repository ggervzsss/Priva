package app.priva.vault

import java.security.SecureRandom

internal enum class Alphabet(val title: String, val characters: String) {
    Upper("Uppercase", "ABCDEFGHIJKLMNOPQRSTUVWXYZ"),
    Lower("Lowercase", "abcdefghijklmnopqrstuvwxyz"),
    Digits("Numbers", "0123456789"),
    Symbols("Symbols", "!@#$%&*+-=?_")
}

internal data class GeneratorOptions(
    val length: Int = PasswordGenerator.DEFAULT,
    val groups: Set<Alphabet> = Alphabet.entries.toSet()
) {
    companion object {
        fun load(length: Int, names: String?): GeneratorOptions {
            val selected = names?.split(',')?.toSet() ?: return GeneratorOptions()
            val groups = Alphabet.entries.filter { it.name in selected }.toSet()
            if (length !in PasswordGenerator.MIN..PasswordGenerator.MAX ||
                groups.isEmpty() || groups.size != selected.size) return GeneratorOptions()
            return GeneratorOptions(length,groups)
        }
    }
}

internal object PasswordGenerator {
    const val DEFAULT = 20
    const val MIN = 16
    const val MAX = 64
    private val random = SecureRandom()

    fun generate(length: Int, groups: Set<Alphabet>): String {
        require(length in MIN..MAX && groups.isNotEmpty())
        val alphabet = groups.joinToString("") { it.characters }
        val candidate = CharArray(length)
        try {
            // Reject whole candidates to keep every valid password equally likely.
            // No fixed positions for required characters and no modulo bias.
            do {
                for (i in candidate.indices) candidate[i] = alphabet[random.nextInt(alphabet.length)]
            } while (!groups.all { group -> candidate.any { it in group.characters } })
            return candidate.concatToString()
        } finally {
            candidate.fill('\u0000')
        }
    }
}
