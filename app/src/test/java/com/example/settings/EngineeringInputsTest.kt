package com.example.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EngineeringInputsTest {
    @Test fun preservesDecimalsAcrossStorageAndDisplay() {
        for (value in listOf(0.0, 0.00001, 15.75, 15.789, 200.0)) {
            assertEquals(value, parseBdi(formatBdi(storedBdi(value.toString()))))
        }
        assertEquals("15,75", formatBdi(15.75))
        assertEquals(15.75, parseBdi(" 15.75 "))
    }

    @Test fun readsLegacyFloatWithoutExtraDigits() {
        assertEquals("15,76", formatBdi(storedBdi(15.76f)))
        assertEquals("15", formatBdi(storedBdi(null)))
    }

    @Test fun rejectsInvalidBdi() {
        for (input in listOf("", "-1", "200,01", "NaN", "Infinity", "1,2.3", "15%", "1e2")) {
            assertNull(input, parseBdi(input))
        }
    }

    @Test fun validatesWholeDays() {
        assertEquals(1, parseValidityDays("1"))
        assertEquals(365, parseValidityDays("365"))
        for (input in listOf("", "0", "1.5", "366", "abc")) {
            assertNull(input, parseValidityDays(input))
        }
    }
}
