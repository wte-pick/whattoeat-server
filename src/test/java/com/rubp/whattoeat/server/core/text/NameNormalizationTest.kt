package com.rubp.whattoeat.server.core.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale

class NameNormalizationTest {

    @Test
    fun normalizeName_shouldTrimLowercaseAndPreserveNonAscii() {
        assertEquals("banana", "  BaNaNa  ".normalizeName())
        assertEquals("mapo tofu", "Mapo Tofu".normalizeName())
        assertEquals("红烧肉", "  红烧肉 ".normalizeName())
    }

    @Test
    fun normalizeName_shouldUseRootLocale() {
        val originalLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale.of("tr", "TR"))
            assertEquals("i", "I".normalizeName())
        } finally {
            Locale.setDefault(originalLocale)
        }
    }
}
