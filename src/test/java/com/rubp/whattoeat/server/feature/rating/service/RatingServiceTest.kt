package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.core.codec.CursorCodec
import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.dish.data.DishEntry
import com.rubp.whattoeat.server.feature.dish.service.DishService
import com.rubp.whattoeat.server.feature.location.data.LocationEntry
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.model.ModerationResponse
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService
import com.rubp.whattoeat.server.feature.rating.data.DishRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.DishRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingCooldownRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedDishRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedStallRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingVoteRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingModerationPayload
import com.rubp.whattoeat.server.feature.rating.exception.RatingCooldownException
import com.rubp.whattoeat.server.feature.rating.exception.RatingDishAlreadyExistsException
import com.rubp.whattoeat.server.feature.rating.exception.RatingDishUnavailableException
import com.rubp.whattoeat.server.feature.rating.exception.RatingForbiddenException
import com.rubp.whattoeat.server.feature.rating.exception.RatingNotFoundException
import com.rubp.whattoeat.server.feature.rating.model.SubmitRatingRequest
import com.rubp.whattoeat.server.feature.rating.model.SubmitRatingResponse
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import com.rubp.whattoeat.server.feature.stall.exception.StallNotFoundException
import com.rubp.whattoeat.server.feature.stall.service.StallService
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Clock
import java.time.Instant

class RatingServiceTest {
    private val stallRatingRepository = mock(StallRatingRepository::class.java)
    private val dishRatingRepository = mock(DishRatingRepository::class.java)
    private val stallRatingVoteRepository = mock(StallRatingVoteRepository::class.java)
    private val ratingCooldownRepository = mock(RatingCooldownRepository::class.java)
    private val ratingUpdatedStallRepository = mock(RatingUpdatedStallRepository::class.java)
    private val ratingUpdatedDishRepository = mock(RatingUpdatedDishRepository::class.java)
    private val accountRepository = mock(AccountRepository::class.java)
    private val stallService = mock(StallService::class.java)
    private val dishService = mock(DishService::class.java)
    private val moderationService = mock(ModerationService::class.java)
    private val clock = mock(Clock::class.java)
    private val service = RatingService(
        stallRatingRepository,
        dishRatingRepository,
        stallRatingVoteRepository,
        ratingCooldownRepository,
        ratingUpdatedStallRepository,
        ratingUpdatedDishRepository,
        accountRepository,
        stallService,
        dishService,
        moderationService,
        mock(CursorCodec::class.java),
        clock
    )

    private val now = Instant.parse("2026-11-30T15:59:59.999Z")
    private val commenterId = 10L
    private val stallId = 20L
    private val ratingId = 30L
    private val stall = StallEntry(
        id = stallId, slot = 1, name = "面馆", location = mock(LocationEntry::class.java), active = true
    )
    private val commenter = mock(AccountEntry::class.java)
    private val dish = DishEntry(id = 40L, name = "红烧肉", stall = stall)

    @BeforeEach
    fun setUp() {
        TransactionSynchronizationManager.initSynchronization()
        `when`(stallService.requireActiveStall(stallId)).thenReturn(stall)
        `when`(clock.instant()).thenReturn(now, now.plusMillis(1))
    }

    @AfterEach
    fun tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization()
        }
    }

    @Test
    fun submitRating_shouldPublishScoreWithDishRatings() {
        val request = SubmitRatingRequest(score = 4.5, anonymous = true, dishIds = listOf(dish.id))
        `when`(dishService.findDishesByIds(stallId, request.dishIds)).thenReturn(listOf(dish))
        stubPublication()

        val response = service.submitRating(commenterId, stallId, request)

        assertEquals(SubmitRatingResponse(published = true, ratingId = ratingId, moderation = null), response)
        verifyNoInteractions(ratingUpdatedStallRepository, ratingUpdatedDishRepository)
        triggerCommit()
        val ratingCaptor = ArgumentCaptor.forClass(StallRatingEntry::class.java)
        verify(stallRatingRepository).save(ratingCaptor.capture())
        val savedRating = ratingCaptor.value
        assertSame(stall, savedRating.stall)
        assertSame(commenter, savedRating.commenter)
        assertEquals(4.5, savedRating.score)
        assertNull(savedRating.comment)
        assertTrue(savedRating.anonymous)
        assertEquals(now, savedRating.createdAt)

        val linksCaptor = ArgumentCaptor.captor<List<DishRatingEntry>>()
        verify(dishRatingRepository).saveAll(linksCaptor.capture())
        val link = linksCaptor.value.single()
        assertSame(savedRating, link.stallRating)
        assertSame(dish, link.dish)

        verify(accountRepository).getReferenceById(commenterId)
        verifyNoMoreInteractions(accountRepository)
        verify(ratingCooldownRepository).tryStartCooldown(commenterId, stallId, now)
        verify(ratingUpdatedStallRepository).add(stallId)
        verify(ratingUpdatedDishRepository).addAll(listOf(dish.id))
        verify(ratingCooldownRepository, never()).clearCooldown(commenterId, stallId, now)
        verifyNoInteractions(moderationService)
    }

    @ParameterizedTest
    @CsvSource(value = ["好吃|", "|水煮鱼"], delimiter = '|')
    fun submitRating_shouldSendCommentOrNewDishForModerationUsingCooldownTime(comment: String?, newDish: String?) {
        val request = SubmitRatingRequest(
            score = 4.5, comment = comment, anonymous = true, dishIds = listOf(dish.id), newDishes = listOfNotNull(newDish)
        )
        val payload = RatingModerationPayload(stallId, 4.5, comment, true, listOf(dish.id), listOfNotNull(newDish))
        val moderation = mock(ModerationResponse::class.java)
        `when`(dishService.findDishesByIds(stallId, request.dishIds)).thenReturn(listOf(dish))
        `when`(ratingCooldownRepository.tryStartCooldown(commenterId, stallId, now)).thenReturn(true)
        `when`(moderationService.submitModeration(
            commenterId, ModerationOperation.CREATE, ModerationResourceType.RATING, payload, null, now
        )).thenReturn(moderation)

        val response = service.submitRating(commenterId, stallId, request)

        assertEquals(SubmitRatingResponse(published = false, ratingId = null, moderation = moderation), response)
        verify(clock).instant()
        verify(ratingCooldownRepository).tryStartCooldown(commenterId, stallId, now)
        verify(moderationService).submitModeration(
            commenterId, ModerationOperation.CREATE, ModerationResourceType.RATING, payload, null, now
        )
        verifyNoInteractions(stallRatingRepository, dishRatingRepository, ratingUpdatedStallRepository, ratingUpdatedDishRepository)
    }

    @Test
    fun submitRating_shouldRejectUnavailableStallBeforeStartingCooldown() {
        `when`(stallService.requireActiveStall(stallId)).thenThrow(StallNotFoundException())

        assertThrows(StallNotFoundException::class.java) {
            service.submitRating(commenterId, stallId, SubmitRatingRequest(score = 4.0))
        }

        verifyNoInteractions(dishService, ratingCooldownRepository, stallRatingRepository, moderationService)
    }

    @Test
    fun submitRating_shouldRejectUnavailableDishesBeforeStartingCooldown() {
        val request = SubmitRatingRequest(score = 4.0, dishIds = listOf(dish.id, 99L))
        `when`(dishService.findDishesByIds(stallId, request.dishIds)).thenReturn(listOf(dish))

        assertThrows(RatingDishUnavailableException::class.java) {
            service.submitRating(commenterId, stallId, request)
        }

        verifyNoInteractions(ratingCooldownRepository, stallRatingRepository, moderationService)
    }

    @Test
    fun submitRating_shouldReportConflictingNewDishNamesInRequestOrder() {
        val request = SubmitRatingRequest(score = 4.0, newDishes = listOf("炒青菜", "水煮鱼", "红烧肉"))
        `when`(dishService.findExistingDishNames(stallId, request.newDishes)).thenReturn(setOf("红烧肉", "炒青菜"))

        val exception = assertThrows(RatingDishAlreadyExistsException::class.java) {
            service.submitRating(commenterId, stallId, request)
        }

        assertEquals(listOf("炒青菜", "红烧肉"), exception.dishNames)
        verifyNoInteractions(ratingCooldownRepository, stallRatingRepository, moderationService)
    }

    @Test
    fun submitRating_shouldRejectActiveCooldown() {
        assertThrows(RatingCooldownException::class.java) {
            service.submitRating(commenterId, stallId, SubmitRatingRequest(score = 4.0))
        }

        verify(ratingCooldownRepository).tryStartCooldown(commenterId, stallId, now)
        verifyNoMoreInteractions(ratingCooldownRepository)
        verifyNoInteractions(stallRatingRepository, moderationService)
    }

    @Test
    fun submitRating_shouldClearCooldownOnceAfterRollbackWhenSavingFails() {
        val failure = stubPublicationFailure()

        val thrown = assertThrows(IllegalStateException::class.java) {
            service.submitRating(commenterId, stallId, SubmitRatingRequest(score = 4.0))
        }
        assertSame(failure, thrown)
        verify(ratingCooldownRepository, never()).clearCooldown(commenterId, stallId, now)

        triggerRollback()

        verify(ratingCooldownRepository).clearCooldown(commenterId, stallId, now)
        verifyNoInteractions(ratingUpdatedStallRepository, ratingUpdatedDishRepository)
    }

    @Test
    fun deleteRating_shouldDeleteAndUpdateRedisOnlyAfterCommit() {
        val inactiveStall = StallEntry(
            id = stallId, slot = 1, name = "面馆", location = mock(LocationEntry::class.java), active = false
        )
        val createdAt = Instant.parse("2026-11-29T08:00:00Z")
        val rating = StallRatingEntry(
            id = ratingId, stall = inactiveStall, commenter = commenter, score = 4.5, createdAt = createdAt
        )
        `when`(commenter.id).thenReturn(commenterId)
        `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(rating)
        `when`(dishRatingRepository.findDishIdsByStallRatingId(ratingId)).thenReturn(listOf(dish.id))

        service.deleteRating(commenterId, ratingId)

        verify(dishRatingRepository).findDishIdsByStallRatingId(ratingId)
        verify(stallRatingRepository).delete(rating)
        verifyNoInteractions(
            stallService, ratingUpdatedStallRepository, ratingUpdatedDishRepository, ratingCooldownRepository
        )

        triggerCommit()

        verify(ratingUpdatedStallRepository).add(stallId)
        verify(ratingUpdatedDishRepository).addAll(listOf(dish.id))
        verify(ratingCooldownRepository).clearCooldown(commenterId, stallId, createdAt)
    }

    @Test
    fun deleteRating_shouldRejectWhenRatingNotFound() {
        `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(null)

        assertThrows(RatingNotFoundException::class.java) {
            service.deleteRating(commenterId, ratingId)
        }

        verify(stallRatingRepository).findByIdForUpdate(ratingId)
        verifyNoMoreInteractions(stallRatingRepository)
        verifyNoInteractions(
            dishRatingRepository, ratingUpdatedStallRepository, ratingUpdatedDishRepository, ratingCooldownRepository
        )
    }

    @Test
    fun deleteRating_shouldRejectWhenNotOwner() {
        val otherCommenter = mock(AccountEntry::class.java)
        `when`(otherCommenter.id).thenReturn(99L)
        val rating = StallRatingEntry(
            id = ratingId, stall = stall, commenter = otherCommenter, score = 4.5, createdAt = now
        )
        `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(rating)

        assertThrows(RatingForbiddenException::class.java) {
            service.deleteRating(commenterId, ratingId)
        }

        verify(stallRatingRepository).findByIdForUpdate(ratingId)
        verifyNoMoreInteractions(stallRatingRepository)
        verifyNoInteractions(
            dishRatingRepository, ratingUpdatedStallRepository, ratingUpdatedDishRepository, ratingCooldownRepository
        )
    }

    private fun triggerCommit() {
        val synchronizations = TransactionSynchronizationManager.getSynchronizations()
        synchronizations.forEach { it.afterCommit() }
        synchronizations.forEach { it.afterCompletion(TransactionSynchronization.STATUS_COMMITTED) }
    }

    private fun triggerRollback() {
        TransactionSynchronizationManager.getSynchronizations().forEach {
            it.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK)
        }
    }

    private fun stubPublication() {
        `when`(ratingCooldownRepository.tryStartCooldown(commenterId, stallId, now)).thenReturn(true)
        `when`(accountRepository.getReferenceById(commenterId)).thenReturn(commenter)
        `when`(stallRatingRepository.save(any(StallRatingEntry::class.java))).thenAnswer {
            it.getArgument<StallRatingEntry>(0).apply { id = ratingId }
        }
    }

    private fun stubPublicationFailure(): IllegalStateException {
        val failure = IllegalStateException("Database unavailable")
        `when`(ratingCooldownRepository.tryStartCooldown(commenterId, stallId, now)).thenReturn(true)
        `when`(accountRepository.getReferenceById(commenterId)).thenReturn(commenter)
        `when`(stallRatingRepository.save(any(StallRatingEntry::class.java))).thenThrow(failure)
        return failure
    }
}
