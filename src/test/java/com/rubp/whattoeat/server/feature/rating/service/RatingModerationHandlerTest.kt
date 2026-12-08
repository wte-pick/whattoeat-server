package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.dish.data.DishEntry
import com.rubp.whattoeat.server.feature.dish.service.DishService
import com.rubp.whattoeat.server.feature.location.data.LocationEntry
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.rating.data.DishRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.DishRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedDishRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedStallRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingModerationPayload
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import com.rubp.whattoeat.server.feature.stall.service.StallService
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import tools.jackson.databind.json.JsonMapper
import java.time.Instant

class RatingModerationHandlerTest {
    private val stallService = mock(StallService::class.java)
    private val dishService = mock(DishService::class.java)
    private val accountRepository = mock(AccountRepository::class.java)
    private val stallRatingRepository = mock(StallRatingRepository::class.java)
    private val dishRatingRepository = mock(DishRatingRepository::class.java)
    private val ratingUpdatedStallRepository = mock(RatingUpdatedStallRepository::class.java)
    private val ratingUpdatedDishRepository = mock(RatingUpdatedDishRepository::class.java)
    private val jsonMapper = JsonMapper.builder().findAndAddModules().build()
    private val handler = RatingModerationHandler(
        stallService,
        dishService,
        accountRepository,
        stallRatingRepository,
        dishRatingRepository,
        ratingUpdatedStallRepository,
        ratingUpdatedDishRepository,
        jsonMapper
    )

    @BeforeEach
    fun setUp() {
        TransactionSynchronizationManager.initSynchronization()
    }

    @AfterEach
    fun tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization()
        }
    }

    @Test
    fun applyCreate_shouldPublishWithRemainingAndResolvedDishesUsingOriginalSubmission() {
        val stall = StallEntry(
            id = 20L, slot = 1, name = "面馆", location = mock(LocationEntry::class.java), active = true
        )
        val commenter = mock(AccountEntry::class.java)
        val existingDish = DishEntry(id = 30L, name = "红烧肉", stall = stall)
        val reusedDish = DishEntry(id = 30L, name = "红烧肉", stall = stall)
        val createdDish = DishEntry(id = 40L, name = "水煮鱼", stall = stall)
        val deletedDishId = 50L
        val submitterId = 10L
        val createdAt = Instant.parse("2026-11-30T15:59:59.999Z")
        val ratingId = 60L
        val payload = RatingModerationPayload(
            stallId = stall.id,
            score = 4.5,
            comment = "好吃",
            anonymous = true,
            dishIds = listOf(existingDish.id, deletedDishId),
            newDishes = listOf(reusedDish.name, createdDish.name)
        )
        `when`(stallService.requireActiveStall(stall.id)).thenReturn(stall)
        `when`(dishService.findDishesByIds(stall.id, payload.dishIds)).thenReturn(listOf(existingDish))
        `when`(dishService.findOrCreateDishes(stall, payload.newDishes)).thenReturn(listOf(reusedDish, createdDish))
        `when`(accountRepository.getReferenceById(submitterId)).thenReturn(commenter)
        `when`(stallRatingRepository.save(any(StallRatingEntry::class.java))).thenAnswer {
            it.getArgument<StallRatingEntry>(0).apply { id = ratingId }
        }

        val result = handler.apply(ModerationOperation.CREATE, null, submitterId, createdAt, jsonMapper.writeValueAsString(payload))

        assertEquals(ModerationResourceType.RATING, handler.resourceType)
        assertEquals(ratingId, result)

        val ratingCaptor = ArgumentCaptor.forClass(StallRatingEntry::class.java)
        verify(stallRatingRepository).save(ratingCaptor.capture())
        val savedRating = ratingCaptor.value
        assertSame(stall, savedRating.stall)
        assertSame(commenter, savedRating.commenter)
        assertEquals(4.5, savedRating.score)
        assertEquals("好吃", savedRating.comment)
        assertTrue(savedRating.anonymous)
        assertEquals(createdAt, savedRating.createdAt)

        val linksCaptor = ArgumentCaptor.captor<List<DishRatingEntry>>()
        verify(dishRatingRepository).saveAll(linksCaptor.capture())
        assertEquals(listOf(existingDish, createdDish), linksCaptor.value.map { it.dish })
        assertTrue(linksCaptor.value.all { it.stallRating === savedRating })

        verify(accountRepository).getReferenceById(submitterId)
        verifyNoMoreInteractions(accountRepository)
        verifyNoInteractions(ratingUpdatedStallRepository, ratingUpdatedDishRepository)

        val synchronizations = TransactionSynchronizationManager.getSynchronizations()
        synchronizations.forEach { it.afterCommit() }
        synchronizations.forEach { it.afterCompletion(TransactionSynchronization.STATUS_COMMITTED) }

        verify(ratingUpdatedStallRepository).add(stall.id)
        verify(ratingUpdatedDishRepository).addAll(listOf(existingDish.id, createdDish.id))
    }

    @Test
    fun applyUpdate_shouldRejectUnsupportedOperation() {
        val exception = assertThrows(IllegalStateException::class.java) {
            handler.apply(ModerationOperation.UPDATE, 60L, 10L, Instant.EPOCH, "{}")
        }

        assertEquals("Unsupported rating moderation operation: UPDATE", exception.message)
        verifyNoInteractions(
            stallService,
            dishService,
            accountRepository,
            stallRatingRepository,
            dishRatingRepository,
            ratingUpdatedStallRepository,
            ratingUpdatedDishRepository
        )
    }
}
