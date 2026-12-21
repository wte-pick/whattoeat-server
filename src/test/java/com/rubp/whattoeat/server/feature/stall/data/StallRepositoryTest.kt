package com.rubp.whattoeat.server.feature.stall.data

import com.rubp.whattoeat.server.core.model.ResourceRatingSummary
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.RepositoryIntegrationTest
import com.rubp.whattoeat.server.testsupport.persistAccount
import com.rubp.whattoeat.server.testsupport.persistDish
import com.rubp.whattoeat.server.testsupport.persistDishRating
import com.rubp.whattoeat.server.testsupport.persistLocation
import com.rubp.whattoeat.server.testsupport.persistStall
import com.rubp.whattoeat.server.testsupport.persistStallRating
import com.rubp.whattoeat.server.testsupport.persistStallRatingVote
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException

@RepositoryIntegrationTest
abstract class StallRepositoryTest {

    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var stallRepository: StallRepository

    @Test
    fun findAllResourceRatingSummaries_shouldOrderByIdAscAndReflectUpdatesAndReset() {
        val locationId = entityManager.persistLocation()
        val stall1Id = entityManager.persistStall(locationId, 2, "档口 1")
        val stall2Id = entityManager.persistStall(locationId, 1, "档口 2")
        entityManager.flush()
        assertTrue(stall1Id < stall2Id)

        assertEquals(1, stallRepository.updateRatingSummaryById(stall1Id, 4.3, 4))
        entityManager.clear()

        assertEquals(
            listOf(
                ResourceRatingSummary(stall1Id, 4.3, 4),
                ResourceRatingSummary(stall2Id, null, 0)
            ),
            stallRepository.findAllResourceRatingSummaries()
        )

        assertEquals(1, stallRepository.updateRatingSummaryById(stall1Id, null, 0))
        entityManager.clear()

        assertEquals(
            listOf(
                ResourceRatingSummary(stall1Id, null, 0),
                ResourceRatingSummary(stall2Id, null, 0)
            ),
            stallRepository.findAllResourceRatingSummaries()
        )
    }

    @Test
    fun activeSlotUniqueIndex_shouldAllowMultipleInactiveStallsAndRejectSecondActiveStallAtSameSlot() {
        val locationId = entityManager.persistLocation()
        val stall1 = entityManager.persist(StallEntry(name = "档口 1", locationId = locationId, active = false))
        val stall2 = entityManager.persist(StallEntry(name = "档口 2", locationId = locationId, active = false))
        entityManager.flush()

        assertEquals(1, stallRepository.insertSlot(stall1.id, 3))
        assertEquals(1, stallRepository.insertSlot(stall2.id, 1))
        assertEquals(1, stallRepository.insertSlot(stall2.id, 3))
        assertEquals(1, stallRepository.updateActiveById(stall1.id, true))

        assertThrows(DataIntegrityViolationException::class.java) {
            stallRepository.updateActiveById(stall2.id, true)
        }
    }

    @Test
    fun deleteStall_shouldCascadeDeleteLinksDishesRatingsDishRatingsAndVotes() {
        val locationId = entityManager.persistLocation()
        val commenterId = entityManager.persistAccount("commenter", ByteArray(32) { 1 })
        val voterId = entityManager.persistAccount("voter", ByteArray(32) { 2 })
        val category = entityManager.persistAndFlush(StallCategoryEntry(name = "面食"))

        val stall = StallEntry(name = "测试档口", locationId = locationId, active = true)
        stall.categories.add(category)
        entityManager.persistAndFlush(stall)
        val stallId = stall.id
        assertEquals(1, stallRepository.insertSlot(stallId, 1))

        val dishId = entityManager.persistDish(stallId, "牛肉面")
        val stallRatingId = entityManager.persistStallRating(
            stallId = stallId,
            commenterId = commenterId,
            score = 4.5,
            comment = "很好吃"
        )
        val dishRatingId = entityManager.persistDishRating(stallRatingId = stallRatingId, dishId = dishId)
        val voteId = entityManager.persistStallRatingVote(stallRatingId = stallRatingId, voterId = voterId, helpful = true)
        entityManager.flush()
        entityManager.clear()

        assertEquals(1L, countRows("stall_slot", "stall_id", stallId))
        assertEquals(1L, countRows("stall_category_link", "stall_id", stallId))
        assertEquals(1L, countRows("dish", "stall_id", stallId))
        assertEquals(1L, countRows("stall_rating", "stall_id", stallId))
        assertEquals(1L, countRows("dish_rating", "id", dishRatingId))
        assertEquals(1L, countRows("stall_rating_vote", "id", voteId))

        val deleted = entityManager.entityManager
            .createNativeQuery("DELETE FROM stall WHERE id = :id")
            .setParameter("id", stallId)
            .executeUpdate()
        assertEquals(1, deleted)
        entityManager.clear()

        assertEquals(0L, countRows("stall", "id", stallId))
        assertEquals(0L, countRows("stall_slot", "stall_id", stallId))
        assertEquals(0L, countRows("stall_category_link", "stall_id", stallId))
        assertEquals(0L, countRows("dish", "stall_id", stallId))
        assertEquals(0L, countRows("stall_rating", "stall_id", stallId))
        assertEquals(0L, countRows("dish_rating", "id", dishRatingId))
        assertEquals(0L, countRows("stall_rating_vote", "id", voteId))

        assertEquals(1L, countRows("stall_category", "id", category.id))
        assertEquals(1L, countRows("location", "id", locationId))
        assertEquals(1L, countRows("account", "id", commenterId))
        assertEquals(1L, countRows("account", "id", voterId))
    }

    private fun countRows(table: String, column: String, value: Long): Long {
        val result = entityManager.entityManager
            .createNativeQuery("SELECT COUNT(*) FROM $table WHERE $column = :value")
            .setParameter("value", value)
            .singleResult as Number
        return result.toLong()
    }
}

@Import(MySqlContainerConfig::class)
class MySqlStallRepositoryTest : StallRepositoryTest()

@Import(PostgresContainerConfig::class)
class PostgresStallRepositoryTest : StallRepositoryTest()
