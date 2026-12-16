package com.rubp.whattoeat.server.core.validation

import jakarta.validation.Validation
import jakarta.validation.Validator
import jakarta.validation.ValidatorFactory
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class DisplaySizeTest {

    private data class OneUnit(@DisplaySize(min = 1, max = 1) val value: String?)
    private data class TwoUnits(@DisplaySize(min = 2, max = 2) val value: String?)
    private data class Mixed(@DisplaySize(min = 3, max = 5) val value: String?)
    private data class ZeroUnits(@DisplaySize(max = 0) val value: String?)
    private data class TwentyUnits(@DisplaySize(max = 20) val value: String?)

    @ParameterizedTest
    @ValueSource(strings = ["A", "z", "0", "9", "_", "#", " ", "\u007F"])
    fun validate_shouldCountAsciiGraphemeAsOne(value: String) {
        assertTrue(validator.validate(OneUnit(value)).isEmpty())
        assertEquals(1, validator.validate(TwoUnits(value)).size)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "中", "𠮷", "カ", "한", "１", "Ａ", "，", "\u3000",
            "é", "e\u0301", "😀", "👍🏽", "👨‍👩‍👧‍👦", "🇨🇳", "1️⃣", "❤️"
        ]
    )
    fun validate_shouldCountNonAsciiAndEmojiGraphemeAsTwo(value: String) {
        assertTrue(validator.validate(TwoUnits(value)).isEmpty())
        assertEquals(1, validator.validate(OneUnit(value)).size)
    }

    @Test
    fun validate_shouldApplyInclusiveBoundsToMixedText() {
        for (invalid in listOf("中", "ab", "A中😀B", "中👨‍👩‍👧‍👦文")) {
            val violations = validator.validate(Mixed(invalid))
            assertEquals(1, violations.size)
            assertEquals("display size must be between 3 and 5", violations.single().message)
        }

        for (valid in listOf("A中", "abc", "🇨🇳🇯🇵", "A中😀")) {
            assertTrue(validator.validate(Mixed(valid)).isEmpty())
        }
    }

    @Test
    fun validate_shouldIgnoreNullAndCountEmptyStringAsZero() {
        assertTrue(validator.validate(Mixed(null)).isEmpty())
        assertTrue(validator.validate(ZeroUnits("")).isEmpty())
        assertEquals(1, validator.validate(ZeroUnits(" ")).size)
        assertEquals(1, validator.validate(Mixed("")).size)
    }

    @Test
    fun validate_shouldAllowMaxStandardEmojiAndRejectExcessiveCodePointsInSingleGrapheme() {
        val maxStandardEmoji = "\uD83E\uDDD1\uD83C\uDFFB\u200D\u2764\uFE0F\u200D\uD83D\uDC8B\u200D\uD83E\uDDD1\uD83C\uDFFE"
        assertTrue(validator.validate(TwoUnits(maxStandardEmoji)).isEmpty())
        assertTrue(validator.validate(TwentyUnits(maxStandardEmoji.repeat(10))).isEmpty())
        assertEquals(1, validator.validate(TwentyUnits(maxStandardEmoji.repeat(11))).size)

        assertTrue(validator.validate(TwoUnits("a" + "\u0301".repeat(9))).isEmpty())
        assertEquals(1, validator.validate(TwoUnits("a" + "\u0301".repeat(10))).size)
        assertEquals(1, validator.validate(TwentyUnits("a" + "\u0301".repeat(10))).size)
        assertEquals(1, validator.validate(TwentyUnits("a" + "\u0301".repeat(500))).size)
    }

    @Test
    fun initialize_shouldRejectInvalidLimits() {
        class Invalid(
            @Suppress("unused") @DisplaySize(min = -1) val negative: String?,
            @Suppress("unused") @DisplaySize(min = 2, max = 1) val reversed: String?
        )

        for (field in listOf("negative", "reversed")) {
            val constraint = Invalid::class.java.getDeclaredField(field).getAnnotation(DisplaySize::class.java)
            assertThrows(IllegalArgumentException::class.java) {
                DisplaySize.DisplaySizeValidator().initialize(constraint)
            }
        }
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
