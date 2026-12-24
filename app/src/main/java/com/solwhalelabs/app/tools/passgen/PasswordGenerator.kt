package com.solwhalelabs.app.tools.passgen

import java.security.SecureRandom

data class PasswordOptions(
    val length: Int = PasswordGenerator.DEFAULT_LENGTH,
    val uppercase: Boolean = true,
    val lowercase: Boolean = true,
    val digits: Boolean = true,
    val symbols: Boolean = true,
    val excludeAmbiguous: Boolean = false,
)

/** Cryptographically strong password generator backed by [SecureRandom]. */
class PasswordGenerator(val random: SecureRandom = SecureRandom()) {

    companion object {
        const val MIN_LENGTH = 8
        const val MAX_LENGTH = 128
        const val DEFAULT_LENGTH = 20

        const val UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        const val LOWERCASE = "abcdefghijklmnopqrstuvwxyz"
        const val DIGITS = "0123456789"
        const val SYMBOLS = "!@#$%^&*()-_=+[]{}|;:,.?"
        const val AMBIGUOUS = "0Oo1lI|"

        fun clampLength(length: Int): Int = length.coerceIn(MIN_LENGTH, MAX_LENGTH)

        fun strip(set: String, excludeAmbiguous: Boolean): String =
            if (excludeAmbiguous) set.filter { it !in AMBIGUOUS } else set

        /** Enabled character sets after applying the ambiguous-character exclusion. */
        fun enabledSets(options: PasswordOptions): List<String> {
            val sets = mutableListOf<String>()
            if (options.uppercase) sets += strip(UPPERCASE, options.excludeAmbiguous)
            if (options.lowercase) sets += strip(LOWERCASE, options.excludeAmbiguous)
            if (options.digits) sets += strip(DIGITS, options.excludeAmbiguous)
            if (options.symbols) sets += strip(SYMBOLS, options.excludeAmbiguous)
            return sets.filter { it.isNotEmpty() }
        }

        fun pool(options: PasswordOptions): String = enabledSets(options).joinToString("")

        fun poolSize(options: PasswordOptions): Int = pool(options).length

        fun entropyBits(options: PasswordOptions): Double =
            EntropyMath.poolEntropy(clampLength(options.length), poolSize(options))

        fun enabledSetCount(options: PasswordOptions): Int =
            listOf(options.uppercase, options.lowercase, options.digits, options.symbols).count { it }
    }

    fun generate(options: PasswordOptions): String {
        val sets = enabledSets(options)
        require(sets.isNotEmpty()) { "At least one character set must be enabled" }
        val length = clampLength(options.length)
        val pool = sets.joinToString("")
        val chars = CharArray(length)
        // Ensure at least one character from each enabled set.
        var i = 0
        for (set in sets) {
            if (i < length) chars[i++] = set[random.nextInt(set.length)]
        }
        while (i < length) {
            chars[i++] = pool[random.nextInt(pool.length)]
        }
        // Fisher-Yates shuffle using SecureRandom.
        for (j in length - 1 downTo 1) {
            val k = random.nextInt(j + 1)
            val tmp = chars[j]
            chars[j] = chars[k]
            chars[k] = tmp
        }
        return String(chars)
    }
}
