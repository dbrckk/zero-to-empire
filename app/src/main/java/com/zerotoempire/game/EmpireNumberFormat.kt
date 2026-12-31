package com.zerotoempire.game

import java.util.Formatter
import java.util.Locale
import kotlin.math.abs

object EmpireNumberFormat {
    private data class UnitDef(val value: Double, val suffix: String)

    private val units = listOf(
        UnitDef(1e33, "Dc"),
        UnitDef(1e30, "No"),
        UnitDef(1e27, "Oc"),
        UnitDef(1e24, "Sp"),
        UnitDef(1e21, "Sx"),
        UnitDef(1e18, "Qi"),
        UnitDef(1e15, "Qa"),
        UnitDef(1e12, "T"),
        UnitDef(1e9, "B"),
        UnitDef(1e6, "M"),
        UnitDef(1e3, "K")
    )

    private class NumericWriter {
        private val buffer = StringBuilder(32)
        private val formatter = Formatter(buffer, Locale.ROOT)

        fun render(locale: Locale, pattern: String, value: Double): String {
            buffer.setLength(0)
            formatter.format(locale, pattern, value)
            return buffer.toString()
        }

        fun render(locale: Locale, pattern: String, value: Double, suffix: String): String {
            buffer.setLength(0)
            formatter.format(locale, pattern, value, suffix)
            return buffer.toString()
        }
    }

    // Formatter and its mutable buffer never cross threads. Pass the current
    // locale on every call so a language change cannot reuse stale separators.
    private val writer = object : ThreadLocal<NumericWriter>() {
        override fun initialValue(): NumericWriter = NumericWriter()
    }

    private val fixedPatterns = arrayOf("%.0f", "%.1f", "%.2f")
    private val compactPatterns = arrayOf("%.0f%s", "%.1f%s", "%.2f%s")

    private fun displayLocale(): Locale =
        if (Locale.getDefault().language == "fr") Locale.FRANCE else Locale.US

    internal fun decimal(value: Double, places: Int): String =
        requireNotNull(writer.get()).render(displayLocale(), fixedPatterns.getOrNull(places) ?: "%.${places}f", value)

    fun compact(value: Double, currency: Boolean = false): String {
        if (value.isNaN()) return if (currency) "$0" else "0"
        if (value == Double.POSITIVE_INFINITY) return if (currency) "$∞" else "∞"
        if (value == Double.NEGATIVE_INFINITY) return if (currency) "-$∞" else "-∞"

        val locale = displayLocale()
        val magnitude = abs(value)
        val unit = units.firstOrNull { magnitude >= it.value }
        val numeric = requireNotNull(writer.get())
        val body = if (unit == null) {
            when {
                magnitude >= 100.0 -> numeric.render(locale, fixedPatterns[0], value)
                magnitude >= 10.0 -> numeric.render(locale, fixedPatterns[1], value)
                else -> numeric.render(locale, fixedPatterns[2], value)
            }
        } else {
            val scaled = value / unit.value
            val decimals = when {
                abs(scaled) >= 100 -> 0
                abs(scaled) >= 10 -> 1
                else -> 2
            }
            val suffix = if (locale == Locale.FRANCE && unit.value == 1e9) "Md" else unit.suffix
            numeric.render(locale, compactPatterns[decimals], scaled, suffix)
        }
        return if (currency) "$${body}" else body
    }

    fun money(value: Double): String = compact(value, currency = true)
}
