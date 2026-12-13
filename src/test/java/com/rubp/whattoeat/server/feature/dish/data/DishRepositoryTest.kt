package com.rubp.whattoeat.server.feature.dish.data

import com.rubp.whattoeat.server.feature.rating.domain.ResourceRatingSummary
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.persistDish
import com.rubp.whattoeat.server.testsupport.persistLocation
import com.rubp.whattoeat.server.testsupport.persistStall
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles

@Tag("integration")
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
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
}

@Import(MySqlContainerConfig::class)
class MySqlDishRepositoryTest : DishRepositoryTest()

@Import(PostgresContainerConfig::class)
class PostgresDishRepositoryTest : DishRepositoryTest()
