package com.rubp.whattoeat.server.core.validation

import jakarta.validation.Validation
import jakarta.validation.Validator
import jakarta.validation.ValidatorFactory
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class CleanTextTest {

    private data class Sample(@CleanText val value: String?)

    @Test
    fun validate_shouldAcceptNormalTextSpacesAndEmoji() {
        val maxStandardEmoji = "\uD83E\uDDD1\uD83C\uDFFB\u200D\u2764\uFE0F\u200D\uD83D\uDC8B\u200D\uD83E\uDDD1\uD83C\uDFFE"
        val validValues = listOf(
            "", "hello", "Tom Jerry", "张三 123_-#", "𠮷", "é", "e\u0301",
            "😀", "👍🏽", "👨‍👩‍👧‍👦", "🇨🇳", "1️⃣", "❤️", maxStandardEmoji
        )

        assertTrue(validator.validate(Sample(null)).isEmpty())
        for (value in validValues) {
            assertTrue(validator.validate(Sample(value)).isEmpty())
        }
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "\u0000", "\t", "\n", "\r", "\u001F",
            "\u007F", "\u0080", "\u0085", "\u009F",
            "a\nb", "a\u0000b"
        ]
    )
    fun validate_shouldRejectControlCharacters(value: String) {
        assertRejected(value)
    }

    @Test
    fun validate_shouldRejectLineAndParagraphSeparators() {
        for (value in listOf("\u2028", "a\u2028b", "\u2029", "a\u2029b")) {
            assertRejected(value)
        }
    }

    @Test
    fun validate_shouldRejectLoneSurrogatesUnassignedAndPrivateUse() {
        val invalidValues = listOf(
            "\uD83D", "\uDE00", "a\uD83Db",
            "\u0378", String(Character.toChars(0x10FFFF)),
            "\uE000", "\uF8FF", String(Character.toChars(0xF0000))
        )
        for (value in invalidValues) {
            assertRejected(value)
        }
    }

    private fun assertRejected(value: String) {
        val violations = validator.validate(Sample(value))
        assertEquals(1, violations.size)
        assertEquals("contains forbidden characters", violations.single().message)
    }

    companion object {
        private val factory: ValidatorFactory = Validation.buildDefaultValidatorFactory()
        private val validator: Validator = factory.validator

        @JvmStatic
        @AfterAll
        fun closeFactory() {
            factory.close()
        }
    }
}
