package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.account.model.AccountBrief
import com.rubp.whattoeat.server.feature.dish.data.DishEntry
import com.rubp.whattoeat.server.feature.dish.model.DishBrief
import com.rubp.whattoeat.server.feature.dish.service.DishService
import com.rubp.whattoeat.server.feature.location.data.LocationEntry
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService
import com.rubp.whattoeat.server.feature.rating.data.DishRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.DishRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingCooldownRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedDishRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedStallRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingVoteEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingVoteRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingSort
import com.rubp.whattoeat.server.feature.rating.domain.RatingVoteType
import com.rubp.whattoeat.server.feature.rating.model.RatingResponse
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import com.rubp.whattoeat.server.feature.stall.service.StallService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import java.time.Clock
import java.time.Instant

class RatingListServiceTest {
    private val stallRatingRepository = mock(StallRatingRepository::class.java)
    private val dishRatingRepository = mock(DishRatingRepository::class.java)
    private val stallRatingVoteRepository = mock(StallRatingVoteRepository::class.java)
    private val stallService = mock(StallService::class.java)
    private val service = RatingService(
        stallRatingRepository,
        dishRatingRepository,
        stallRatingVoteRepository,
        mock(RatingCooldownRepository::class.java),
        mock(RatingUpdatedStallRepository::class.java),
        mock(RatingUpdatedDishRepository::class.java),
        mock(AccountRepository::class.java),
        stallService,
        mock(DishService::class.java),
        mock(ModerationService::class.java),
        mock(Clock::class.java)
    )

    private val stallId = 20L
    private val viewerId = 10L
    private val otherUserId = 11L
    private val stall = StallEntry(
        id = stallId, slot = 1, name = "面馆", location = mock(LocationEntry::class.java), active = true
    )

    @BeforeEach
    fun setUp() {
        `when`(stallService.requireActiveStall(stallId)).thenReturn(stall)
    }

    @Test
    fun listRatings_shouldAssembleDishesVotesAnonymityAndMineForViewer() {
        val viewer = account(viewerId, "本人")
        val other = account(otherUserId, "张三")
        val dish = DishEntry(id = 40L, name = "红烧肉", stall = stall)
        val myAnonymousRating = StallRatingEntry(
            id = 100L, stall = stall, commenter = viewer, score = 4.5, comment = "好吃",
            anonymous = true, createdAt = Instant.parse("2026-12-07T10:00:00Z"),
            helpfulCount = 5L, unhelpfulCount = 2L, hotScore = 0.4
        )
        val otherPublicRating = StallRatingEntry(
            id = 101L, stall = stall, commenter = other, score = 3.0, comment = null,
            anonymous = false, createdAt = Instant.parse("2026-12-07T09:00:00Z"),
            helpfulCount = 1L, unhelpfulCount = 0L, hotScore = 0.1
        )
        `when`(stallRatingRepository.findLatestByStallId(stallId))
            .thenReturn(listOf(myAnonymousRating, otherPublicRating))
        `when`(dishRatingRepository.findByStallRatingIdIn(listOf(100L, 101L)))
            .thenReturn(listOf(DishRatingEntry(id = 1L, stallRating = myAnonymousRating, dish = dish)))
        `when`(stallRatingVoteRepository.findByStallRatingIdInAndVoterId(listOf(100L, 101L), viewerId))
            .thenReturn(
                listOf(
                    StallRatingVoteEntry(
                        id = 9L, stallRating = myAnonymousRating, voter = viewer,
                        voteType = RatingVoteType.HELPFUL, createdAt = Instant.parse("2026-12-07T11:00:00Z")
                    )
                )
            )

        val result = service.listRatings(stallId, RatingSort.LATEST, viewerId)

        assertEquals(
            listOf(
                RatingResponse(
                    id = 100L,
                    score = 4.5,
                    comment = "好吃",
                    commenter = null,
                    mine = true,
                    dishes = listOf(DishBrief(40L, "红烧肉")),
                    helpfulCount = 5L,
                    myVote = RatingVoteType.HELPFUL,
                    createdAt = Instant.parse("2026-12-07T10:00:00Z")
                ),
                RatingResponse(
                    id = 101L,
                    score = 3.0,
                    comment = null,
                    commenter = AccountBrief(otherUserId, "张三"),
                    mine = false,
                    dishes = emptyList(),
                    helpfulCount = 1L,
                    myVote = null,
                    createdAt = Instant.parse("2026-12-07T09:00:00Z")
                )
            ),
            result
        )
    }

    @ParameterizedTest
    @EnumSource(RatingSort::class)
    fun listRatings_shouldDispatchSortAndSkipVoteQueryForGuest(sort: RatingSort) {
        val author = account(otherUserId, "张三")
        val rating = StallRatingEntry(
            id = 101L, stall = stall, commenter = author, score = 4.0, comment = "不错",
            anonymous = false, createdAt = Instant.parse("2026-12-07T09:00:00Z"), helpfulCount = 2L
        )
        when (sort) {
            RatingSort.LATEST -> `when`(stallRatingRepository.findLatestByStallId(stallId)).thenReturn(listOf(rating))
            RatingSort.OLDEST -> `when`(stallRatingRepository.findOldestByStallId(stallId)).thenReturn(listOf(rating))
            RatingSort.HOT -> `when`(stallRatingRepository.findHotByStallId(stallId)).thenReturn(listOf(rating))
        }
        `when`(dishRatingRepository.findByStallRatingIdIn(listOf(101L))).thenReturn(emptyList())

        val result = service.listRatings(stallId, sort, null)

        when (sort) {
            RatingSort.LATEST -> verify(stallRatingRepository).findLatestByStallId(stallId)
            RatingSort.OLDEST -> verify(stallRatingRepository).findOldestByStallId(stallId)
            RatingSort.HOT -> verify(stallRatingRepository).findHotByStallId(stallId)
        }
        verifyNoInteractions(stallRatingVoteRepository)
        assertEquals(
            listOf(
                RatingResponse(
                    id = 101L,
                    score = 4.0,
                    comment = "不错",
                    commenter = AccountBrief(otherUserId, "张三"),
                    mine = false,
                    dishes = emptyList(),
                    helpfulCount = 2L,
                    myVote = null,
                    createdAt = Instant.parse("2026-12-07T09:00:00Z")
                )
            ),
            result
        )
    }

    @Test
    fun listRatings_shouldReturnEmptyWithoutBatchQueriesWhenNoRatings() {
        `when`(stallRatingRepository.findLatestByStallId(stallId)).thenReturn(emptyList())

        val result = service.listRatings(stallId, RatingSort.LATEST, viewerId)

        assertEquals(emptyList<RatingResponse>(), result)
        verifyNoInteractions(dishRatingRepository, stallRatingVoteRepository)
    }

    private fun account(id: Long, username: String): AccountEntry {
        val account = mock(AccountEntry::class.java)
        `when`(account.id).thenReturn(id)
        `when`(account.username).thenReturn(username)
        return account
    }
}
