package com.solwhalelabs.app.tools.passgen

import java.util.Locale
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow

/** Entropy and offline brute-force crack-time helpers. */
object EntropyMath {
    /** Assumed offline guessing rate: 100 billion guesses per second. */
    const val GUESSES_PER_SECOND = 100_000_000_000.0

    /** Entropy of [length] independent picks from a pool of [poolSize] symbols. */
    fun poolEntropy(length: Int, poolSize: Int): Double {
        if (length <= 0 || poolSize <= 1) return 0.0
        return length * log2(poolSize.toDouble())
    }

    fun formatBits(bits: Double): String = String.format(Locale.UK, "%.1f bits", bits)

    fun unit(value: Double, name: String): String {
        val n = value.toLong().coerceAtLeast(1L)
        return if (n == 1L) "1 " + name else n.toString() + " " + name + "s"
    }

    /** Human-readable crack-time tier, e.g. "< 1 second", "4 days", "180 years", "Centuries+". */
    fun crackTime(bits: Double): String {
        val log10Seconds = (bits - 1.0) * log10(2.0) - log10(GUESSES_PER_SECOND)
        if (log10Seconds < 0.0) return "< 1 second"
        if (log10Seconds >= 15.0) return "Centuries+"
        val seconds = 10.0.pow(log10Seconds)
        if (seconds < 60.0) return unit(seconds, "second")
        val minutes = seconds / 60.0
        if (minutes < 60.0) return unit(minutes, "minute")
        val hours = minutes / 60.0
        if (hours < 24.0) return unit(hours, "hour")
        val days = hours / 24.0
        if (days < 365.0) return unit(days, "day")
        val years = days / 365.25
        if (years < 1000.0) return unit(years, "year")
        val centuries = years / 100.0
        if (centuries < 10_000.0) return unit(centuries, "century")
        if (centuries < 1_000_000_000.0) return String.format(Locale.UK, "%.3g centuries", centuries)
        return "Centuries+"
    }

    fun strengthLabel(bits: Double): String = when {
        bits < 40.0 -> "Weak"
        bits < 60.0 -> "Fair"
        bits < 80.0 -> "Strong"
        bits < 128.0 -> "Very strong"
        else -> "Extreme"
    }

    /** Fraction 0..1 for the strength meter (128 bits = full). */
    fun meterFraction(bits: Double): Float = (bits / 128.0).coerceIn(0.0, 1.0).toFloat()
}
