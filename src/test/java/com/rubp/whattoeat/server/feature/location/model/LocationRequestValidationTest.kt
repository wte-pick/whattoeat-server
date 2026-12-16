package com.rubp.whattoeat.server.feature.location.model

import com.rubp.whattoeat.server.feature.location.domain.BuildingKind
import jakarta.validation.Validation
import jakarta.validation.Validator
import jakarta.validation.ValidatorFactory
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LocationRequestValidationTest {

    @Test
    fun campusRequest_shouldValidateDisplaySizeAndCleanText() {
        for (validName in listOf("主校区", " 主 校区 ", "a".repeat(40), "中".repeat(20))) {
            assertTrue(validator.validate(CampusRequest(validName)).isEmpty())
        }

        for (invalidName in listOf("   ", "a".repeat(41), "中".repeat(21), "主\n校区", "主\uE000校区", "a" + "\u0301".repeat(10))) {
            assertFalse(validator.validate(CampusRequest(invalidName)).isEmpty())
        }
    }

    @Test
    fun createBuildingRequest_shouldValidateDisplaySizeAndCleanText() {
        for (validName in listOf("第一食堂", " 第一 食堂 ", "a".repeat(40), "中".repeat(20))) {
            assertTrue(validator.validate(CreateBuildingRequest(validName, BuildingKind.CANTEEN)).isEmpty())
        }

        for (invalidName in listOf("   ", "a".repeat(41), "中".repeat(21), "第一\n食堂", "第一\uE000食堂", "a" + "\u0301".repeat(10))) {
            assertFalse(validator.validate(CreateBuildingRequest(invalidName, BuildingKind.CANTEEN)).isEmpty())
        }
    }

    @Test
    fun updateBuildingRequest_shouldAllowNullAndValidateDisplaySizeAndCleanText() {
        assertTrue(validator.validate(UpdateBuildingRequest(kind = BuildingKind.CANTEEN)).isEmpty())

        for (validName in listOf("第一食堂", "a".repeat(40), "中".repeat(20))) {
            assertTrue(validator.validate(UpdateBuildingRequest(name = validName)).isEmpty())
        }

        for (invalidName in listOf("   ", "a".repeat(41), "中".repeat(21), "第一\n食堂", "a" + "\u0301".repeat(10))) {
            assertFalse(validator.validate(UpdateBuildingRequest(name = invalidName)).isEmpty())
        }
    }

    @Test
    fun locationRequest_shouldValidateDisplaySizeAndCleanText() {
        for (validName in listOf("二楼东区", " 二楼 东区 ", "a".repeat(40), "中".repeat(20))) {
            assertTrue(validator.validate(LocationRequest(validName)).isEmpty())
        }

        for (invalidName in listOf("   ", "a".repeat(41), "中".repeat(21), "二楼\n东区", "二楼\uE000东区", "a" + "\u0301".repeat(10))) {
            assertFalse(validator.validate(LocationRequest(invalidName)).isEmpty())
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
