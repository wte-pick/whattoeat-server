package com.rubp.whattoeat.server.feature.rating.service

import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.rating.data.RatingCooldownRepository
import com.rubp.whattoeat.server.feature.rating.domain.RatingModerationPayload
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import tools.jackson.databind.json.JsonMapper
import java.time.Instant

class RatingModerationDismissHandlerTest {
    private val ratingCooldownRepository = mock(RatingCooldownRepository::class.java)
    private val jsonMapper = JsonMapper.builder().findAndAddModules().build()
    private val handler = RatingModerationDismissHandler(ratingCooldownRepository, jsonMapper)
    private val submitterId = 10L
    private val stallId = 20L
    private val createdAt = Instant.parse("2026-11-30T15:59:59.999Z")
    private val payloadJson = jsonMapper.writeValueAsString(
        RatingModerationPayload(stallId, 4.5, "好吃", false, emptyList(), emptyList())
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
    fun onDismissed_shouldClearCooldownOnlyAfterCommit() {
        handler.onDismissed(submitterId, createdAt, payloadJson)

        assertEquals(ModerationResourceType.RATING, handler.resourceType)
        verifyNoInteractions(ratingCooldownRepository)
        val synchronization = TransactionSynchronizationManager.getSynchronizations().single()
        synchronization.afterCommit()
        synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED)
        verify(ratingCooldownRepository).clearCooldown(submitterId, stallId, createdAt)
    }

    @Test
    fun onDismissed_shouldKeepCooldownAfterRollback() {
        handler.onDismissed(submitterId, createdAt, payloadJson)

        TransactionSynchronizationManager.getSynchronizations().single()
            .afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK)
        verifyNoInteractions(ratingCooldownRepository)
    }
}
