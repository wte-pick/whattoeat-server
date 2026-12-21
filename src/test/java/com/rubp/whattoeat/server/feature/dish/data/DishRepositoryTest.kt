package com.rubp.whattoeat.server.feature.dish.data

import com.rubp.whattoeat.server.core.data.isUniqueViolation
import com.rubp.whattoeat.server.core.model.ResourceRatingSummary
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.RepositoryIntegrationTest
import com.rubp.whattoeat.server.testsupport.persistDish
import com.rubp.whattoeat.server.testsupport.persistLocation
import com.rubp.whattoeat.server.testsupport.persistStall
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException

@RepositoryIntegrationTest
abstract class DishRepositoryTest {

    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var dishRepository: DishRepository

    @Test
    fun findIdsByStallIdAndIdIn_shouldOnlyReturnRequestedIdsAtStallInIdOrder() {
        val locationId = entityManager.persistLocation()
        val stallId = entityManager.persistStall(locationId, 1, "档口 1")
        val otherStallId = entityManager.persistStall(locationId, 2, "档口 2")
        val firstId = entityManager.persistDish(stallId, "米饭")
        val secondId = entityManager.persistDish(stallId, "红烧肉")
        val otherId = entityManager.persistDish(otherStallId, "米饭")
        entityManager.persistDish(stallId, "水煮鱼")

        assertEquals(
            listOf(firstId, secondId),
            dishRepository.findIdsByStallIdAndIdIn(stallId, listOf(otherId, secondId, firstId))
        )
    }

    @Test
    fun findAllResourceRatingSummaries_shouldOrderByIdAscAndReflectUpdatesAndReset() {
        val locationId = entityManager.persistLocation()
        val stall1Id = entityManager.persistStall(locationId, 2, "档口 1")
        val stall2Id = entityManager.persistStall(locationId, 1, "档口 2")
        val dish1Id = entityManager.persistDish(stall1Id, "菜品 1")
        val dish2Id = entityManager.persistDish(stall2Id, "菜品 2")
        entityManager.flush()
        assertTrue(dish1Id < dish2Id)

        assertEquals(1, dishRepository.updateRatingSummaryById(dish2Id, 3.8, 3))
        entityManager.clear()

        assertEquals(
            listOf(
                ResourceRatingSummary(dish1Id, null, 0),
                ResourceRatingSummary(dish2Id, 3.8, 3)
            ),
            dishRepository.findAllResourceRatingSummaries()
        )

        assertEquals(1, dishRepository.updateRatingSummaryById(dish2Id, null, 0))
        entityManager.clear()

        assertEquals(
            listOf(
                ResourceRatingSummary(dish1Id, null, 0),
                ResourceRatingSummary(dish2Id, null, 0)
            ),
            dishRepository.findAllResourceRatingSummaries()
        )
    }

    @Test
    fun normalizedNameQueries_shouldMatchCaseInsensitivelyAndAllowRecase() {
        val locationId = entityManager.persistLocation()
        val stallId = entityManager.persistStall(locationId, 1, "档口 1")
        val otherStallId = entityManager.persistStall(locationId, 2, "档口 2")
        val dishId = entityManager.persistDish(stallId, "Banana")
        entityManager.persistDish(otherStallId, "banana")
        entityManager.flush()

        assertTrue(dishRepository.existsByStallIdAndNormalizedName(stallId, "banana"))
        assertEquals(dishId, dishRepository.findIdByStallIdAndNormalizedName(stallId, "banana"))
        assertEquals(
            listOf(dishId),
            dishRepository.findByStallIdAndNormalizedNameIn(stallId, listOf("banana", "apple")).map { it.id }
        )

        assertEquals(1, dishRepository.updateNameById(dishId, "BANANA"))
        entityManager.clear()

        val updated = dishRepository.findById(dishId).orElseThrow()
        assertEquals("BANANA", updated.name)
        assertEquals("banana", updated.normalizedName)
        assertNull(dishRepository.findIdByStallIdAndNormalizedName(stallId, "apple"))
    }

    @Test
    fun save_shouldRejectCaseInsensitiveDuplicateNameInSameStall() {
        val locationId = entityManager.persistLocation()
        val stallId = entityManager.persistStall(locationId, 1, "档口 1")
        entityManager.persistDish(stallId, "Banana")
        entityManager.flush()

        val exception = assertThrows(DataIntegrityViolationException::class.java) {
            entityManager.persistAndFlush(DishEntry(name = "banana", stallId = stallId))
        }
        assertTrue(exception.isUniqueViolation())
    }

    @Test
    fun updateNameById_shouldRejectCaseInsensitiveDuplicateNameInSameStall() {
        val locationId = entityManager.persistLocation()
        val stallId = entityManager.persistStall(locationId, 1, "档口 1")
        entityManager.persistDish(stallId, "Banana")
        val appleId = entityManager.persistDish(stallId, "Apple")
        entityManager.flush()

        val exception = assertThrows(DataIntegrityViolationException::class.java) {
            dishRepository.updateNameById(appleId, "bAnAnA")
        }
        assertTrue(exception.isUniqueViolation())
    }
}

@Import(MySqlContainerConfig::class)
class MySqlDishRepositoryTest : DishRepositoryTest()

@Import(PostgresContainerConfig::class)
class PostgresDishRepositoryTest : DishRepositoryTest()
