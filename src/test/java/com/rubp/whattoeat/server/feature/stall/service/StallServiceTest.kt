package com.rubp.whattoeat.server.feature.stall.service

import com.rubp.whattoeat.server.feature.location.service.LocationService
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationDetails
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService
import com.rubp.whattoeat.server.feature.stall.data.StallCategoryRepository
import com.rubp.whattoeat.server.feature.stall.data.StallRepository
import com.rubp.whattoeat.server.feature.stall.domain.StallModerationPayload
import com.rubp.whattoeat.server.feature.stall.exception.LocationUnavailableException
import com.rubp.whattoeat.server.feature.stall.model.CreateStallRequest
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`

class StallServiceTest {
    private val stalls = mock(StallRepository::class.java)
    private val categories = mock(StallCategoryRepository::class.java)
    private val locations = mock(LocationService::class.java)
    private val moderationService = mock(ModerationService::class.java)
    private val service = StallService(stalls, categories, locations, moderationService)

    @Test
    fun submitStall_shouldCheckLocationAndSubmitForModerationWithoutCreatingStall() {
        val request = CreateStallRequest(setOf(7, 3), " Noodle Stall ", 30L)
        val payload = StallModerationPayload(setOf(3, 7), "Noodle Stall", 30L)
        val moderation = mock(ModerationDetails::class.java)
        `when`(locations.findLocationNameById(30L)).thenReturn("一楼")
        `when`(moderationService.submitModeration(
            10L, ModerationOperation.CREATE, ModerationResourceType.STALL, payload
        )).thenReturn(moderation)

        val result = service.submitStall(10L, request)

        assertSame(moderation, result)
        val order = inOrder(locations, moderationService)
        order.verify(locations).findLocationNameById(30L)
        order.verify(moderationService).submitModeration(
            10L, ModerationOperation.CREATE, ModerationResourceType.STALL, payload
        )
        verifyNoInteractions(stalls, categories)
    }

    @Test
    fun submitStall_shouldRejectMissingLocationBeforeSubmittingForModeration() {
        assertThrows(LocationUnavailableException::class.java) {
            service.submitStall(10L, CreateStallRequest(setOf(7, 3), "Noodle Stall", 30L))
        }

        verifyNoInteractions(moderationService, stalls, categories)
    }
}
