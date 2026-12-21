package com.rubp.whattoeat.server.feature.stall.data

import com.rubp.whattoeat.server.core.data.isUniqueViolation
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

    @Autowired
    private lateinit var stallCategoryRepository: StallCategoryRepository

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
    fun findAllAndFindById_shouldReturnSortedSlotsAndOrderStallsByMinimumSlotThenId() {
        val locationId = entityManager.persistLocation()
        val a = entityManager.persistStall(locationId, 9, "档口 A")
        val b = entityManager.persistStall(locationId, 7, "档口 B")
        val c = entityManager.persist(StallEntry(name = "档口 C", locationId = locationId, active = false))
        entityManager.flush()
        assertEquals(1, stallRepository.insertSlot(a, 2))
        assertEquals(1, stallRepository.insertSlot(b, 1))
        assertEquals(1, stallRepository.insertSlot(b, 5))
        assertEquals(1, stallRepository.insertSlot(c.id, 1))
        entityManager.clear()

        val stalls = stallRepository.findAll(locationId, null, null)
        assertEquals(listOf(b, c.id, a), stalls.map { it.id })
        assertEquals(listOf(1, 5, 7), stalls.first().slots.map { it.slot })
        assertEquals(listOf(b, a), stallRepository.findAll(locationId, null, true).map { it.id })

        entityManager.clear()
        val detail = stallRepository.findById(a).orElseThrow()
        entityManager.clear()
        assertEquals(listOf(2, 9), detail.slots.map { it.slot })
    }

    @Test
    fun moveStall_shouldReplaceSlotsAcrossLocationsEvenWhenTheOldNumberIsTaken() {
        val from = entityManager.persistLocation()
        val to = entityManager.persistLocation("第二校区")
        val id = entityManager.persistStall(from, 16, "面馆")
        entityManager.persistStall(to, 16, "饭馆")
        entityManager.flush()
        entityManager.clear()

        assertEquals("面馆", stallRepository.findNameByIdForUpdate(id))
        assertEquals(1, stallRepository.updateNameById(id, "新面馆"))
        assertEquals(id, stallRepository.findIdForUpdate(id))
        assertEquals(1, stallRepository.deleteSlotsByStallId(id))
        assertEquals(1, stallRepository.updateLocationById(id, to))
        assertEquals(1, stallRepository.insertSlot(id, 20))
        assertEquals(1, stallRepository.insertSlot(id, 18))

        val stall = stallRepository.findById(id).orElseThrow()
        assertEquals("新面馆", stall.name)
        assertEquals(to, stall.locationId)
        assertEquals(listOf(18, 20), stall.slots.map { it.slot })
        assertTrue(stall.slots.all { it.active && it.locationId == to })
    }

    @Test
    fun updateStall_shouldCascadeLocationAndActiveToAllItsSlotsOnly() {
        val from = entityManager.persistLocation()
        val to = entityManager.persistLocation("第二校区")
        val id = entityManager.persist(StallEntry(name = "面馆", locationId = from, active = false)).id
        val otherId = entityManager.persistStall(to, 23, "饭馆")
        entityManager.flush()
        assertEquals(1, stallRepository.insertSlot(id, 16))
        assertEquals(1, stallRepository.insertSlot(id, 19))

        fun assertSlotState(locationId: Long, active: Boolean) {
            // 直接重读铺位表，避免一级缓存掩盖数据库的级联更新结果。
            entityManager.clear()
            val slots = entityManager.entityManager.createQuery(
                "select s from StallSlotEntry s where s.stallId in :ids order by s.slot",
                StallSlotEntry::class.java
            ).setParameter("ids", listOf(id, otherId)).resultList

            assertEquals(listOf(16, 19, 23), slots.map { it.slot })
            assertEquals(listOf(id, id, otherId), slots.map { it.stallId })
            assertEquals(listOf(locationId, locationId, to), slots.map { it.locationId })
            assertEquals(listOf(active, active, true), slots.map { it.active })
        }

        assertSlotState(from, false)

        assertEquals(1, stallRepository.updateLocationById(id, to))
        assertSlotState(to, false)

        assertEquals(1, stallRepository.updateActiveById(id, true))
        assertSlotState(to, true)

        assertEquals(1, stallRepository.updateLocationById(id, from))
        assertSlotState(from, true)

        assertEquals(1, stallRepository.updateActiveById(id, false))
        assertSlotState(from, false)

        val updated = entityManager.entityManager
            .createQuery("update StallEntry s set s.locationId = :locationId, s.active = :active where s.id = :id")
            .setParameter("locationId", to)
            .setParameter("active", true)
            .setParameter("id", id)
            .executeUpdate()
        assertEquals(1, updated)
        assertSlotState(to, true)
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

    @Test
    fun stallCategory_shouldRejectCaseInsensitiveDuplicateName() {
        entityManager.persistAndFlush(StallCategoryEntry(name = "Fast Food"))

        val exception = assertThrows(DataIntegrityViolationException::class.java) {
            stallCategoryRepository.saveAndFlush(StallCategoryEntry(name = "fast food"))
        }
        assertTrue(exception.isUniqueViolation())
    }

    @Test
    fun stallCategory_updateNameById_shouldAllowRecaseAndKeepNormalizedNameInSync() {
        val category = entityManager.persistAndFlush(StallCategoryEntry(name = "Fast Food"))

        assertEquals(1, stallCategoryRepository.updateNameById(category.id, "fast FOOD"))
        entityManager.clear()

        val updated = stallCategoryRepository.findById(category.id).orElseThrow()
        assertEquals("fast FOOD", updated.name)
        assertEquals("fast food", updated.normalizedName)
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
