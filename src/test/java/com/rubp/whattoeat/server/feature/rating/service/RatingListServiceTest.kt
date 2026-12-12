package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.core.codec.CursorCodec
import com.rubp.whattoeat.server.core.model.CursorPageResponse
import com.rubp.whattoeat.server.feature.account.model.AccountBrief
import com.rubp.whattoeat.server.feature.account.service.AccountService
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
import com.rubp.whattoeat.server.feature.rating.domain.StallRatingCursor
import com.rubp.whattoeat.server.feature.rating.model.RatingResponse
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import com.rubp.whattoeat.server.feature.stall.service.StallService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.Mockito.mock
import org.mockito.Mockito.only
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import java.time.Clock
import java.time.Instant

class RatingListServiceTest {
    private val stallRatingRepository = mock(StallRatingRepository::class.java)
    private val dishRatingRepository = mock(DishRatingRepository::class.java)
    private val stallRatingVoteRepository = mock(StallRatingVoteRepository::class.java)
    private val accountService = mock(AccountService::class.java)
    private val stallService = mock(StallService::class.java)
    private val cursorCodec = mock(CursorCodec::class.java)
    private val service = RatingService(
        stallRatingRepository,
        dishRatingRepository,
        stallRatingVoteRepository,
        mock(RatingCooldownRepository::class.java),
        mock(RatingUpdatedStallRepository::class.java),
        mock(RatingUpdatedDishRepository::class.java),
        accountService,
        stallService,
        mock(DishService::class.java),
        mock(ModerationService::class.java),
        cursorCodec,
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
        `when`(accountService.findUsernamesByIds(listOf(otherUserId))).thenReturn(mapOf(otherUserId to "张三"))
    }

    @Test
    fun listRatings_shouldAssembleDishesVotesAnonymityAndMineForViewer() {
        val dish = DishEntry(id = 40L, name = "红烧肉", stall = stall)
        val myAnonymousRating = StallRatingEntry(
            id = 100L, stall = stall, commenterId = viewerId, score = 4.5, comment = "好吃",
            anonymous = true, createdAt = Instant.parse("2026-12-07T10:00:00Z"),
            helpfulCount = 5L, unhelpfulCount = 2L, hotScore = 0.4
        )
        val otherPublicRating = StallRatingEntry(
            id = 101L, stall = stall, commenterId = otherUserId, score = 3.0, comment = null,
            anonymous = false, createdAt = Instant.parse("2026-12-07T09:00:00Z"),
            helpfulCount = 1L, unhelpfulCount = 0L, hotScore = 0.1
        )
        `when`(stallRatingRepository.findLatestByStallId(stallId, 21))
            .thenReturn(listOf(myAnonymousRating, otherPublicRating))
        `when`(dishRatingRepository.findByStallRatingIdIn(listOf(100L, 101L)))
            .thenReturn(listOf(DishRatingEntry(id = 1L, stallRating = myAnonymousRating, dish = dish)))
        `when`(stallRatingVoteRepository.findByStallRatingIdInAndVoterId(listOf(100L, 101L), viewerId))
            .thenReturn(
                listOf(
                    StallRatingVoteEntry(
                        id = 9L, stallRating = myAnonymousRating, voterId = viewerId,
                        voteType = RatingVoteType.HELPFUL, createdAt = Instant.parse("2026-12-07T11:00:00Z")
                    )
                )
            )
        `when`(
            cursorCodec.encode(
                StallRatingCursor.ByTime(Instant.parse("2026-12-07T09:00:00Z"), 101L),
                "rating:stall:list:$stallId:LATEST"
            )
        ).thenReturn("end-cursor")

        val result = service.listRatings(viewerId, stallId, RatingSort.LATEST, null, 20)

        verify(accountService, only()).findUsernamesByIds(listOf(otherUserId))
        assertEquals(
            CursorPageResponse(
                items = listOf(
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
                endCursor = "end-cursor",
                hasMore = false
            ),
            result
        )
    }

    @Test
    fun listRatings_shouldLoadPublicCommentersInOneBatch() {
        val first = StallRatingEntry(
            id = 101L, stall = stall, commenterId = viewerId, score = 4.0, createdAt = Instant.EPOCH.plusSeconds(1)
        )
        val second = StallRatingEntry(
            id = 100L, stall = stall, commenterId = otherUserId, score = 3.0, createdAt = Instant.EPOCH
        )
        `when`(stallRatingRepository.findLatestByStallId(stallId, 21)).thenReturn(listOf(first, second))
        `when`(accountService.findUsernamesByIds(listOf(viewerId, otherUserId)))
            .thenReturn(mapOf(otherUserId to "张三", viewerId to "本人"))

        val result = service.listRatings(viewerId, stallId, RatingSort.LATEST, null, 20)

        verify(accountService, only()).findUsernamesByIds(listOf(viewerId, otherUserId))
        assertEquals(listOf(AccountBrief(viewerId, "本人"), AccountBrief(otherUserId, "张三")), result.items.map { it.commenter })
    }

    @ParameterizedTest
    @EnumSource(RatingSort::class)
    fun listRatings_shouldDispatchSortAndSkipVoteQueryForGuest(sort: RatingSort) {
        val rating = StallRatingEntry(
            id = 101L, stall = stall, commenterId = otherUserId, score = 4.0, comment = "不错",
            anonymous = false, createdAt = Instant.parse("2026-12-07T09:00:00Z"), helpfulCount = 2L
        )
        when (sort) {
            RatingSort.LATEST -> `when`(stallRatingRepository.findLatestByStallId(stallId, 11)).thenReturn(listOf(rating))
            RatingSort.OLDEST -> `when`(stallRatingRepository.findOldestByStallId(stallId, 11)).thenReturn(listOf(rating))
            RatingSort.HOT -> `when`(stallRatingRepository.findHotByStallId(stallId, 11)).thenReturn(listOf(rating))
        }
        `when`(dishRatingRepository.findByStallRatingIdIn(listOf(101L))).thenReturn(emptyList())
        val expectedCursor = when (sort) {
            RatingSort.LATEST, RatingSort.OLDEST -> StallRatingCursor.ByTime(rating.createdAt, 101L)
            RatingSort.HOT -> StallRatingCursor.ByHotness(0.0, 2L, rating.createdAt, 101L)
        }
        `when`(cursorCodec.encode(expectedCursor, "rating:stall:list:$stallId:${sort.name}"))
            .thenReturn("cursor-${sort.name}")

        val result = service.listRatings(null, stallId, sort, null, 10)

        when (sort) {
            RatingSort.LATEST -> verify(stallRatingRepository).findLatestByStallId(stallId, 11)
            RatingSort.OLDEST -> verify(stallRatingRepository).findOldestByStallId(stallId, 11)
            RatingSort.HOT -> verify(stallRatingRepository).findHotByStallId(stallId, 11)
        }
        verifyNoInteractions(stallRatingVoteRepository)
        assertEquals(
            CursorPageResponse(
                items = listOf(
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
                endCursor = "cursor-${sort.name}",
                hasMore = false
            ),
            result
        )
    }

    @ParameterizedTest
    @EnumSource(RatingSort::class)
    fun listRatings_shouldDecodeAfterCursorSlicePageAndSetHasMore(sort: RatingSort) {
        val first = StallRatingEntry(
            id = 101L, stall = stall, commenterId = otherUserId, score = 4.0, comment = "不错",
            anonymous = false, createdAt = Instant.parse("2026-12-07T09:00:00Z"),
            helpfulCount = 2L, hotScore = 0.4
        )
        val extra = StallRatingEntry(
            id = 102L, stall = stall, commenterId = 12L, score = 3.0, comment = "一般",
            anonymous = false, createdAt = Instant.parse("2026-12-07T08:00:00Z"),
            helpfulCount = 1L, hotScore = 0.2
        )
        val scope = "rating:stall:list:$stallId:${sort.name}"
        val cursorTime = Instant.parse("2026-12-07T10:00:00Z")
        when (sort) {
            RatingSort.LATEST -> {
                `when`(cursorCodec.decode("raw-cursor", scope, StallRatingCursor.ByTime::class.java))
                    .thenReturn(StallRatingCursor.ByTime(cursorTime, 200L))
                `when`(stallRatingRepository.findLatestAfterByStallId(stallId, cursorTime, 200L, 2))
                    .thenReturn(listOf(first, extra))
                `when`(cursorCodec.encode(StallRatingCursor.ByTime(first.createdAt, 101L), scope))
                    .thenReturn("next-cursor")
            }
            RatingSort.OLDEST -> {
                `when`(cursorCodec.decode("raw-cursor", scope, StallRatingCursor.ByTime::class.java))
                    .thenReturn(StallRatingCursor.ByTime(cursorTime, 200L))
                `when`(stallRatingRepository.findOldestAfterByStallId(stallId, cursorTime, 200L, 2))
                    .thenReturn(listOf(first, extra))
                `when`(cursorCodec.encode(StallRatingCursor.ByTime(first.createdAt, 101L), scope))
                    .thenReturn("next-cursor")
            }
            RatingSort.HOT -> {
                `when`(cursorCodec.decode("raw-cursor", scope, StallRatingCursor.ByHotness::class.java))
                    .thenReturn(StallRatingCursor.ByHotness(0.8, 5L, cursorTime, 200L))
                `when`(stallRatingRepository.findHotAfterByStallId(stallId, 0.8, 5L, cursorTime, 200L, 2))
                    .thenReturn(listOf(first, extra))
                `when`(cursorCodec.encode(StallRatingCursor.ByHotness(0.4, 2L, first.createdAt, 101L), scope))
                    .thenReturn("next-cursor")
            }
        }
        `when`(dishRatingRepository.findByStallRatingIdIn(listOf(101L))).thenReturn(emptyList())

        val result = service.listRatings(null, stallId, sort, "raw-cursor", 1)

        when (sort) {
            RatingSort.LATEST -> verify(stallRatingRepository).findLatestAfterByStallId(stallId, cursorTime, 200L, 2)
            RatingSort.OLDEST -> verify(stallRatingRepository).findOldestAfterByStallId(stallId, cursorTime, 200L, 2)
            RatingSort.HOT -> verify(stallRatingRepository).findHotAfterByStallId(stallId, 0.8, 5L, cursorTime, 200L, 2)
        }
        verify(accountService, only()).findUsernamesByIds(listOf(otherUserId))
        verify(dishRatingRepository).findByStallRatingIdIn(listOf(101L))
        verifyNoInteractions(stallRatingVoteRepository)
        assertEquals(listOf(101L), result.items.map { it.id })
        assertEquals("next-cursor", result.endCursor)
        assertEquals(true, result.hasMore)
    }

    @Test
    fun listRatings_shouldReturnEmptyWithoutBatchQueriesWhenNoRatings() {
        `when`(stallRatingRepository.findLatestByStallId(stallId, 21)).thenReturn(emptyList())

        val result = service.listRatings(viewerId, stallId, RatingSort.LATEST, null, 20)

        assertEquals(CursorPageResponse<RatingResponse>(emptyList(), null, false), result)
        verifyNoInteractions(accountService, dishRatingRepository, stallRatingVoteRepository, cursorCodec)
    }
}
