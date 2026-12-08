package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import com.rubp.whattoeat.server.feature.audit.service.AdminAuditService
import com.rubp.whattoeat.server.feature.location.data.LocationEntry
import com.rubp.whattoeat.server.feature.rating.data.DishRatingRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedDishRepository
import com.rubp.whattoeat.server.feature.rating.data.RatingUpdatedStallRepository
import com.rubp.whattoeat.server.feature.rating.data.StallRatingEntry
import com.rubp.whattoeat.server.feature.rating.data.StallRatingRepository
import com.rubp.whattoeat.server.feature.rating.exception.RatingNotFoundException
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Instant

class RatingAdminServiceTest {
    private val stallRatingRepository = mock(StallRatingRepository::class.java)
    private val dishRatingRepository = mock(DishRatingRepository::class.java)
    private val ratingUpdatedStallRepository = mock(RatingUpdatedStallRepository::class.java)
    private val ratingUpdatedDishRepository = mock(RatingUpdatedDishRepository::class.java)
    private val adminAuditService = mock(AdminAuditService::class.java)
    private val service = RatingAdminService(
        stallRatingRepository,
        dishRatingRepository,
        ratingUpdatedStallRepository,
        ratingUpdatedDishRepository,
        adminAuditService
    )

    private val ratingId = 30L
    private val stallId = 20L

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
    fun deleteRating_shouldDeleteRecordAuditAndMarkUpdatedOnlyAfterCommit() {
        val inactiveStall = StallEntry(
            id = stallId, slot = 1, name = "面馆", location = mock(LocationEntry::class.java), active = false
        )
        val rating = StallRatingEntry(
            id = ratingId,
            stall = inactiveStall,
            commenter = mock(AccountEntry::class.java),
            score = 4.5,
            createdAt = Instant.parse("2026-11-30T04:00:00Z")
        )
        `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(rating)
        `when`(dishRatingRepository.findDishIdsByStallRatingId(ratingId)).thenReturn(listOf(40L))

        service.deleteRating(ratingId)

        verify(dishRatingRepository).findDishIdsByStallRatingId(ratingId)
        verify(stallRatingRepository).delete(rating)
        verify(adminAuditService).record(
            AuditOperation.DELETE,
            AuditResourceType.RATING,
            ratingId,
            "audit.rating.delete",
            ratingId,
            stallId
        )
        verifyNoInteractions(ratingUpdatedStallRepository, ratingUpdatedDishRepository)

        val synchronizations = TransactionSynchronizationManager.getSynchronizations()
        synchronizations.forEach { it.afterCommit() }
        synchronizations.forEach { it.afterCompletion(TransactionSynchronization.STATUS_COMMITTED) }

        verify(ratingUpdatedStallRepository).add(stallId)
        verify(ratingUpdatedDishRepository).addAll(listOf(40L))
    }

    @Test
    fun deleteRating_shouldRejectWhenRatingNotFound() {
        `when`(stallRatingRepository.findByIdForUpdate(ratingId)).thenReturn(null)

        assertThrows(RatingNotFoundException::class.java) {
            service.deleteRating(ratingId)
        }

        verify(stallRatingRepository).findByIdForUpdate(ratingId)
        verifyNoMoreInteractions(stallRatingRepository)
        verifyNoInteractions(
            dishRatingRepository,
            adminAuditService,
            ratingUpdatedStallRepository,
            ratingUpdatedDishRepository
        )
    }
}
