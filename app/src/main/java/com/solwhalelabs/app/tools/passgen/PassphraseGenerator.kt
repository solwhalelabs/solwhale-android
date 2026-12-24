package com.solwhalelabs.app.tools.passgen

import java.security.SecureRandom
import kotlin.math.log2

enum class Separator(val label: String, val value: String) {
    HYPHEN("-", "-"),
    DOT(".", "."),
    UNDERLINE("_", "_"),
    SPACE("Space", " "),
    NONE("None", ""),
}

data class PassphraseOptions(
    val wordCount: Int = PassphraseGenerator.DEFAULT_WORDS,
    val separator: Separator = Separator.HYPHEN,
    val capitalise: Boolean = false,
    val appendDigit: Boolean = false,
)

/** Diceware-style passphrase generator using a bundled offline wordlist and [SecureRandom]. */
class PassphraseGenerator(
    val words: List<String>,
    val random: SecureRandom = SecureRandom(),
) {
    companion object {
        const val MIN_WORDS = 3
        const val MAX_WORDS = 10
        const val DEFAULT_WORDS = 5
        const val MIN_WORDLIST_SIZE = 1024

        fun clampWordCount(count: Int): Int = count.coerceIn(MIN_WORDS, MAX_WORDS)

        fun parseWordlist(text: String): List<String> =
            text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

        fun entropyBits(options: PassphraseOptions, wordlistSize: Int): Double {
            if (wordlistSize <= 1) return 0.0
            val base = clampWordCount(options.wordCount) * log2(wordlistSize.toDouble())
            return base + if (options.appendDigit) log2(10.0) else 0.0
        }
    }

    init {
        require(words.size >= MIN_WORDLIST_SIZE) { "Wordlist must contain at least 1024 words" }
    }

    val wordlistSize: Int get() = words.size

    fun entropyBits(options: PassphraseOptions): Double = entropyBits(options, wordlistSize)

    fun generate(options: PassphraseOptions): String {
        val count = clampWordCount(options.wordCount)
        val picked = (0 until count).map {
            val word = words[random.nextInt(words.size)]
            if (options.capitalise) word.replaceFirstChar { c -> c.uppercaseChar() } else word
        }
        var phrase = picked.joinToString(options.separator.value)
        if (options.appendDigit) {
            phrase += options.separator.value + random.nextInt(10).toString()
        }
        return phrase
    }
}
