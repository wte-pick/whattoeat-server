package com.rubp.whattoeat.server.feature.stall.service

import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import com.rubp.whattoeat.server.feature.audit.service.AdminAuditService
import com.rubp.whattoeat.server.feature.location.service.LocationService
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService
import com.rubp.whattoeat.server.feature.stall.data.StallCategoryRepository
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import com.rubp.whattoeat.server.feature.stall.data.StallRepository
import com.rubp.whattoeat.server.feature.stall.exception.LocationUnavailableException
import com.rubp.whattoeat.server.feature.stall.exception.StallNotFoundException
import com.rubp.whattoeat.server.feature.stall.model.ChangeStallActiveRequest
import com.rubp.whattoeat.server.feature.stall.model.ChangeStallPositionRequest
import com.rubp.whattoeat.server.feature.stall.model.CreateStallRequest
import com.rubp.whattoeat.server.feature.stall.model.RenameStallRequest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.only
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`

class StallAdminServiceTest {
    private val stalls = mock(StallRepository::class.java)
    private val categories = mock(StallCategoryRepository::class.java)
    private val locations = mock(LocationService::class.java)
    private val audit = mock(AdminAuditService::class.java)
    private val stallService = StallService(stalls, categories, locations, mock(ModerationService::class.java))
    private val service = StallAdminService(stalls, categories, stallService, audit)

    @Test
    fun createStall_shouldKeepLocationIdAndReuseLocationNameForAudit() {
        `when`(locations.findLocationNameById(30L)).thenReturn("一楼")
        `when`(stalls.save(any(StallEntry::class.java))).thenAnswer {
            it.getArgument<StallEntry>(0).apply { id = 50L }
        }

        `when`(stalls.insertSlot(50L, 3)).thenReturn(1)
        `when`(stalls.insertSlot(50L, 7)).thenReturn(1)

        val response = service.createStall(CreateStallRequest(setOf(7, 3), "面馆", 30L))

        assertEquals(50L, response.id)
        assertEquals(30L, response.locationId)
        assertEquals(listOf(3, 7), response.slots)
        assertFalse(response.active)
        verify(locations, only()).findLocationNameById(30L)
        verify(audit).record(AuditOperation.CREATE, AuditResourceType.STALL, 50L, "audit.stall.create", "面馆", "一楼", listOf(3, 7))
    }

    @Test
    fun createStall_shouldRejectMissingLocationBeforeSavingOrAuditing() {
        assertThrows(LocationUnavailableException::class.java) {
            service.createStall(CreateStallRequest(setOf(3), "面馆", 30L))
        }

        verifyNoInteractions(stalls, audit)
    }

    @Test
    fun renameStall_shouldOnlyUpdateAndAuditTheName() {
        `when`(stalls.findNameByIdForUpdate(50L)).thenReturn("面馆")

        service.renameStall(50L, RenameStallRequest(" 新面馆 "))

        verify(stalls).updateNameById(50L, "新面馆")
        verify(audit).record(AuditOperation.UPDATE, AuditResourceType.STALL, 50L, "audit.stall.rename", "面馆", "新面馆")
        verifyNoInteractions(locations)
    }

    @Test
    fun renameStall_shouldSkipUnchangedName() {
        `when`(stalls.findNameByIdForUpdate(50L)).thenReturn("面馆")

        service.renameStall(50L, RenameStallRequest(" 面馆 "))

        verify(stalls, only()).findNameByIdForUpdate(50L)
        verifyNoInteractions(audit)
    }

    @Test
    fun changeStallPosition_shouldReleaseOldSlotsBeforeMovingAndAuditTheNewPosition() {
        `when`(stalls.findActiveByIdForUpdate(50L)).thenReturn(true)
        `when`(locations.findLocationNameById(31L)).thenReturn("二楼")
        `when`(stalls.insertSlot(50L, 3)).thenReturn(1)
        `when`(stalls.insertSlot(50L, 7)).thenReturn(1)

        service.changeStallPosition(50L, ChangeStallPositionRequest(31L, setOf(7, 3)))

        val order = inOrder(stalls, locations, audit)
        order.verify(stalls).findActiveByIdForUpdate(50L)
        order.verify(locations).findLocationNameById(31L)
        order.verify(stalls).existsOccupiedSlots(50L, 31L, setOf(7, 3))
        order.verify(stalls).deleteSlotsByStallId(50L)
        order.verify(stalls).updateLocationById(50L, 31L)
        order.verify(stalls).insertSlot(50L, 3)
        order.verify(stalls).insertSlot(50L, 7)
        order.verify(audit).record(
            AuditOperation.UPDATE, AuditResourceType.STALL, 50L, "audit.stall.position_updated", "二楼", listOf(3, 7)
        )
    }

    @Test
    fun changeStallPosition_shouldRejectMissingStallOrLocationBeforeDeletingSlots() {
        val request = ChangeStallPositionRequest(31L, setOf(7))
        `when`(stalls.findActiveByIdForUpdate(51L)).thenReturn(null)
        assertThrows(StallNotFoundException::class.java) { service.changeStallPosition(51L, request) }

        `when`(stalls.findActiveByIdForUpdate(50L)).thenReturn(true)
        assertThrows(LocationUnavailableException::class.java) { service.changeStallPosition(50L, request) }

        val order = inOrder(stalls)
        order.verify(stalls).findActiveByIdForUpdate(51L)
        order.verify(stalls).findActiveByIdForUpdate(50L)
        order.verifyNoMoreInteractions()
        verifyNoInteractions(audit)
    }

    @Test
    fun changeStallPosition_shouldSkipOccupancyCheckForInactiveStall() {
        `when`(stalls.findActiveByIdForUpdate(50L)).thenReturn(false)
        `when`(locations.findLocationNameById(31L)).thenReturn("二楼")
        `when`(stalls.insertSlot(50L, 7)).thenReturn(1)

        service.changeStallPosition(50L, ChangeStallPositionRequest(31L, setOf(7)))

        verify(stalls, never()).existsOccupiedSlots(50L, 31L, setOf(7))
        verify(stalls).insertSlot(50L, 7)
    }

    @Test
    fun changeStallActive_shouldSkipOccupancyCheckWhenDeactivating() {
        `when`(stalls.updateActiveById(50L, false)).thenReturn(1)

        service.changeStallActive(50L, ChangeStallActiveRequest(false))

        verify(stalls, only()).updateActiveById(50L, false)
    }
}
