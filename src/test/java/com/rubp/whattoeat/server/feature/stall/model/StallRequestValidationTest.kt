package com.rubp.whattoeat.server.feature.stall.model

import jakarta.validation.Validation
import jakarta.validation.Validator
import jakarta.validation.ValidatorFactory
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StallRequestValidationTest {

    @Test
    fun stallCategoryRequest_shouldValidateDisplaySizeAndCleanText() {
        for (validName in listOf("川菜", " 川 菜 ", "a".repeat(20), "中".repeat(10))) {
            assertTrue(validator.validate(StallCategoryRequest(validName)).isEmpty())
        }

        for (invalidName in listOf("   ", "a".repeat(21), "中".repeat(11), "川\n菜", "川\uE000菜", "a" + "\u0301".repeat(10))) {
            assertFalse(validator.validate(StallCategoryRequest(invalidName)).isEmpty())
        }
    }

    @Test
    fun createStallRequest_shouldValidateDisplaySizeAndCleanText() {
        for (validName in listOf("沙县小吃", " 沙县 小吃 ", "a".repeat(40), "中".repeat(20))) {
            assertTrue(validator.validate(CreateStallRequest(setOf(1), validName, 10L)).isEmpty())
        }

        for (invalidName in listOf("   ", "a".repeat(41), "中".repeat(21), "沙县\n小吃", "沙县\uE000小吃", "a" + "\u0301".repeat(10))) {
            assertFalse(validator.validate(CreateStallRequest(setOf(1), invalidName, 10L)).isEmpty())
        }
    }

    @Test
    fun createAndChangePosition_shouldValidateSlotCountAndValues() {
        for (slots in listOf(emptySet(), setOf(0), setOf(2, -1), (1..11).toSet())) {
            assertFalse(validator.validate(CreateStallRequest(slots, "面馆", 10L)).isEmpty())
            assertFalse(validator.validate(ChangeStallPositionRequest(10L, slots)).isEmpty())
        }

        for (slots in listOf(setOf(7, 3), (1..10).toSet())) {
            assertTrue(validator.validate(CreateStallRequest(slots, "面馆", 10L)).isEmpty())
            assertTrue(validator.validate(ChangeStallPositionRequest(10L, slots)).isEmpty())
        }
    }

    @Test
    fun renameStallRequest_shouldValidateDisplaySizeAndCleanText() {
        for (validName in listOf("沙县小吃", "a".repeat(40), "中".repeat(20))) {
            assertTrue(validator.validate(RenameStallRequest(name = validName)).isEmpty())
        }

        for (invalidName in listOf("   ", "a".repeat(41), "中".repeat(21), "沙县\n小吃", "a" + "\u0301".repeat(10))) {
            assertFalse(validator.validate(RenameStallRequest(name = invalidName)).isEmpty())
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
