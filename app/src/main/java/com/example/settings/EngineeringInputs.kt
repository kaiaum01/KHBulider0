package com.example.settings

import java.math.BigDecimal

private val decimalInput = Regex("""[0-9]+(?:[.,][0-9]+)?""")

internal fun parseBdi(input: String): Double? {
    val value = input.trim()
    if (!decimalInput.matches(value)) return null
    return value.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..200.0 }
}

internal fun parseValidityDays(input: String): Int? =
    input.trim().toIntOrNull()?.takeIf { it in 1..365 }

internal fun formatBdi(value: Double): String =
    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', ',')

// Older versions stored Float. Convert its decimal representation before widening.
internal fun storedBdi(value: Any?): Double =
    value?.toString()?.toDoubleOrNull()?.takeIf { it in 0.0..200.0 } ?: 15.0
