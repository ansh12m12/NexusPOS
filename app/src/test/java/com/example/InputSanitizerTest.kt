package com.example

import com.example.core.util.NexusFormatters
import org.junit.Assert.assertEquals
import org.junit.Test

class InputSanitizerTest {

    @Test
    fun sanitizeDecimalInput_stripsLettersSpacesAndCommas() {
        assertEquals("1250.50", NexusFormatters.sanitizeDecimalInput("₹ 1,250.50 abc"))
        assertEquals("", NexusFormatters.sanitizeDecimalInput("Infinity"))
        assertEquals("", NexusFormatters.sanitizeDecimalInput("NaN"))
        assertEquals("", NexusFormatters.sanitizeDecimalInput("   "))
    }

    @Test
    fun sanitizeDecimalInput_keepsSingleDotAndCapsDecimals() {
        assertEquals("12.34", NexusFormatters.sanitizeDecimalInput("12.3456", maxDecimals = 2))
        assertEquals("12.34", NexusFormatters.sanitizeDecimalInput("12.3.4", maxDecimals = 2))
        assertEquals("0.375", NexusFormatters.sanitizeDecimalInput("0.3759", maxDecimals = 3))
        assertEquals(".5", NexusFormatters.sanitizeDecimalInput(".5", maxDecimals = 2))
        assertEquals(".", NexusFormatters.sanitizeDecimalInput("...", maxDecimals = 2))
        assertEquals("123", NexusFormatters.sanitizeDecimalInput("123.45", maxDecimals = 0))
    }

    @Test
    fun sanitizeDecimalInput_handlesNegativeFlagAndMaxIntDigits() {
        assertEquals("50.25", NexusFormatters.sanitizeDecimalInput("-50.25", allowNegative = false))
        assertEquals("-50.25", NexusFormatters.sanitizeDecimalInput("-50.25", allowNegative = true))
        assertEquals("-5025", NexusFormatters.sanitizeDecimalInput("--50-25", allowNegative = true))
        assertEquals("12345.67", NexusFormatters.sanitizeDecimalInput("123456789.67", maxDecimals = 2, maxIntDigits = 5))
    }

    @Test
    fun sanitizeIntegerInput_keepsDigitsOnlyAndCapsLength() {
        assertEquals("", NexusFormatters.sanitizeIntegerInput(""))
        assertEquals("1250", NexusFormatters.sanitizeIntegerInput("1,250 pts"))
        assertEquals("1234567", NexusFormatters.sanitizeIntegerInput("1234567890", maxLength = 7))
        assertEquals("", NexusFormatters.sanitizeIntegerInput("abc", maxLength = 5))
        assertEquals("", NexusFormatters.sanitizeIntegerInput("123", maxLength = 0))
    }
}
