package com.rubp.whattoeat.server.feature.stall.service

import com.rubp.whattoeat.server.feature.location.service.LocationService
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService
import com.rubp.whattoeat.server.feature.stall.data.StallCategoryRepository
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import com.rubp.whattoeat.server.feature.stall.data.StallRepository
import com.rubp.whattoeat.server.feature.stall.domain.StallModerationPayload
import com.rubp.whattoeat.server.feature.stall.exception.LocationUnavailableException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import tools.jackson.databind.json.JsonMapper
import java.time.Instant

class StallModerationHandlerTest {
    private val stalls = mock(StallRepository::class.java)
    private val locations = mock(LocationService::class.java)
    private val stallService = StallService(
        stalls, mock(StallCategoryRepository::class.java), locations, mock(ModerationService::class.java)
    )
    private val mapper = JsonMapper.builder().findAndAddModules().build()
    private val handler = StallModerationHandler(stallService, mapper)
    private val payload = mapper.writeValueAsString(StallModerationPayload(setOf(7, 3), "Noodle Stall", 30L))

    @Test
    fun applyCreate_shouldRecheckLocationAndSaveInactiveStall() {
        `when`(locations.findLocationNameById(30L)).thenReturn("一楼")
        `when`(stalls.save(any(StallEntry::class.java))).thenAnswer {
            it.getArgument<StallEntry>(0).apply { id = 50L }
        }

        `when`(stalls.insertSlot(50L, 3)).thenReturn(1)
        `when`(stalls.insertSlot(50L, 7)).thenReturn(1)

        val stallId = handler.apply(ModerationOperation.CREATE, null, 10L, Instant.EPOCH, payload)

        assertEquals(ModerationResourceType.STALL, handler.resourceType)
        assertEquals(50L, stallId)
        val order = inOrder(locations, stalls)
        order.verify(locations).findLocationNameById(30L)
        val stall = ArgumentCaptor.forClass(StallEntry::class.java)
        order.verify(stalls).save(stall.capture())
        assertEquals("Noodle Stall", stall.value.name)
        order.verify(stalls).insertSlot(50L, 3)
        order.verify(stalls).insertSlot(50L, 7)
        assertEquals(30L, stall.value.locationId)
        assertFalse(stall.value.active)
    }

    @Test
    fun applyCreate_shouldNotSaveStallWhenLocationIsNoLongerAvailable() {
        assertThrows(LocationUnavailableException::class.java) {
            handler.apply(ModerationOperation.CREATE, null, 10L, Instant.EPOCH, payload)
        }

        verifyNoInteractions(stalls)
    }
}
