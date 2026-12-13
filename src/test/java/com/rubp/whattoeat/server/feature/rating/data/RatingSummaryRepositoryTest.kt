package com.rubp.whattoeat.server.feature.rating.data

import com.rubp.whattoeat.server.feature.dish.data.DishEntry
import com.rubp.whattoeat.server.feature.dish.data.DishRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingScoreRecord
import com.rubp.whattoeat.server.feature.rating.domain.ResourceRatingSummary
import com.rubp.whattoeat.server.testsupport.MySqlContainerConfig
import com.rubp.whattoeat.server.testsupport.PostgresContainerConfig
import com.rubp.whattoeat.server.testsupport.persistAccount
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
import java.time.Instant

@Tag("integration")
@DataJpaTest(showSql = false)
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
abstract class RatingSummaryRepositoryTest {

    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Autowired
    private lateinit var stallRatingRepository: StallRatingRepository

    @Autowired
    private lateinit var dishRatingRepository: DishRatingRepository

    @Autowired
    private lateinit var dishRepository: DishRepository

    @Test
    fun findScoreRecords_shouldFilterAndOrderByCreatedAtDescThenIdDesc() {
        val fixture = createBaseFixture()
        val stall1Id = entityManager.persistStall(fixture.locationId, 1, "档口 1")
        val stall2Id = entityManager.persistStall(fixture.locationId, 2, "档口 2")
        val unratedStallId = entityManager.persistStall(fixture.locationId, 3, "档口 3")
        val dish1 = entityManager.persist(DishEntry(name = "菜品 1", stallId = stall1Id))
        val dish2 = entityManager.persist(DishEntry(name = "菜品 2", stallId = stall2Id))
        val unratedDish = entityManager.persist(DishEntry(name = "菜品 3", stallId = unratedStallId))

        val t1 = Instant.EPOCH.plusSeconds(60)
        val t2 = Instant.EPOCH.plusSeconds(120)
        val t3 = Instant.EPOCH.plusSeconds(180)

        val r1 = entityManager.persist(
            StallRatingEntry(stallId = stall2Id, commenterId = fixture.secondaryCommenterId, score = 3.0, createdAt = t3)
        )
        val r2 = entityManager.persist(
            StallRatingEntry(stallId = stall1Id, commenterId = fixture.primaryCommenterId, score = 4.5, createdAt = t2)
        )
        val r3 = entityManager.persist(
            StallRatingEntry(stallId = stall1Id, commenterId = fixture.primaryCommenterId, score = 2.0, createdAt = t2)
        )
        val r4 = entityManager.persist(
            StallRatingEntry(stallId = stall1Id, commenterId = fixture.secondaryCommenterId, score = 5.0, createdAt = t1)
        )
        assertTrue(r1.id < r2.id && r2.id < r3.id && r3.id < r4.id)

        val d3 = entityManager.persist(DishRatingEntry(stallRating = r3, dish = dish1))
        entityManager.persist(DishRatingEntry(stallRating = r4, dish = dish1))
        val d2 = entityManager.persist(DishRatingEntry(stallRating = r2, dish = dish1))
        entityManager.persist(DishRatingEntry(stallRating = r1, dish = dish2))
        entityManager.flush()
        entityManager.clear()
        assertTrue(d3.id < d2.id)

        val commenter1Id = fixture.primaryCommenterId
        val commenter2Id = fixture.secondaryCommenterId

        val stall1Records = listOf(
            RatingScoreRecord(stall1Id, commenter1Id, 2.0),
            RatingScoreRecord(stall1Id, commenter1Id, 4.5),
            RatingScoreRecord(stall1Id, commenter2Id, 5.0)
        )
        val dish1Records = listOf(
            RatingScoreRecord(dish1.id, commenter1Id, 2.0),
            RatingScoreRecord(dish1.id, commenter1Id, 4.5),
            RatingScoreRecord(dish1.id, commenter2Id, 5.0)
        )

        assertEquals(
            listOf(RatingScoreRecord(stall2Id, commenter2Id, 3.0)) + stall1Records,
            stallRatingRepository.findAllScoreRecords()
        )
        assertEquals(
            listOf(RatingScoreRecord(dish2.id, commenter2Id, 3.0)) + dish1Records,
            dishRatingRepository.findAllScoreRecords()
        )
        assertEquals(
            stall1Records,
            stallRatingRepository.findScoreRecords(listOf(stall1Id, unratedStallId))
        )
        assertEquals(
            dish1Records,
            dishRatingRepository.findScoreRecords(listOf(dish1.id, unratedDish.id))
        )
    }

    @Test
    fun findAllResourceRatingSummaries_shouldOrderByIdAscAndReflectUpdatesAndReset() {
        val locationId = entityManager.persistLocation()
        val stall1Id = entityManager.persistStall(locationId, 2, "档口 1")
        val stall2Id = entityManager.persistStall(locationId, 1, "档口 2")
        val dish1 = entityManager.persist(DishEntry(name = "菜品 1", stallId = stall1Id))
        val dish2 = entityManager.persist(DishEntry(name = "菜品 2", stallId = stall2Id))
        entityManager.flush()
        assertTrue(dish1.id < dish2.id)

        assertEquals(1, dishRepository.updateRatingSummaryById(dish2.id, 3.8, 3))
        entityManager.clear()

        assertEquals(
            listOf(
                ResourceRatingSummary(dish1.id, null, 0),
                ResourceRatingSummary(dish2.id, 3.8, 3)
            ),
            dishRepository.findAllResourceRatingSummaries()
        )

        assertEquals(1, dishRepository.updateRatingSummaryById(dish2.id, null, 0))
        entityManager.clear()

        assertEquals(
            listOf(
                ResourceRatingSummary(dish1.id, null, 0),
                ResourceRatingSummary(dish2.id, null, 0)
            ),
            dishRepository.findAllResourceRatingSummaries()
        )
    }

    @Test
    fun removeStallRating_shouldCascadeDeleteDishRating() {
        val fixture = createBaseFixture()
        val stallId = entityManager.persistStall(fixture.locationId, 1, "档口 1")
        val dish = entityManager.persist(DishEntry(name = "菜品 1", stallId = stallId))

        val t1 = Instant.EPOCH.plusSeconds(60)
        val t2 = Instant.EPOCH.plusSeconds(120)
        val r1 = entityManager.persist(
            StallRatingEntry(stallId = stallId, commenterId = fixture.primaryCommenterId, score = 4.0, createdAt = t1)
        )
        entityManager.persist(DishRatingEntry(stallRating = r1, dish = dish))
        val r2 = entityManager.persist(
            StallRatingEntry(stallId = stallId, commenterId = fixture.primaryCommenterId, score = 5.0, createdAt = t2)
        )
        val dishRatingToDelete = entityManager.persist(DishRatingEntry(stallRating = r2, dish = dish))
        entityManager.flush()
        // 清空一级缓存后再删除 StallRatingEntry，避免缓存中残留由数据库外键 ON DELETE CASCADE 级联删除的 DishRatingEntry。
        entityManager.clear()

        val reference = entityManager.entityManager.getReference(StallRatingEntry::class.java, r2.id)
        entityManager.remove(reference)
        entityManager.flush()

        val deletedDishRatingRows = entityManager.entityManager
            .createNativeQuery("select id from dish_rating where id = :id")
            .setParameter("id", dishRatingToDelete.id)
            .resultList
        assertTrue(deletedDishRatingRows.isEmpty())

        val commenter1Id = fixture.primaryCommenterId
        assertEquals(
            listOf(RatingScoreRecord(stallId, commenter1Id, 4.0)),
            stallRatingRepository.findAllScoreRecords()
        )
        assertEquals(
            listOf(RatingScoreRecord(dish.id, commenter1Id, 4.0)),
            dishRatingRepository.findAllScoreRecords()
        )
    }

    private fun createBaseFixture(): BaseFixture {
        val locationId = entityManager.persistLocation()
        val primaryCommenterId = entityManager.persistAccount("reviewer1", ByteArray(32) { 1 })
        val secondaryCommenterId = entityManager.persistAccount("reviewer2", ByteArray(32) { 2 })
        return BaseFixture(locationId, primaryCommenterId, secondaryCommenterId)
    }

    private data class BaseFixture(
        val locationId: Long,
        val primaryCommenterId: Long,
        val secondaryCommenterId: Long
    )
}

@Import(MySqlContainerConfig::class)
class MySqlRatingSummaryRepositoryTest : RatingSummaryRepositoryTest()

@Import(PostgresContainerConfig::class)
class PostgresRatingSummaryRepositoryTest : RatingSummaryRepositoryTest()
