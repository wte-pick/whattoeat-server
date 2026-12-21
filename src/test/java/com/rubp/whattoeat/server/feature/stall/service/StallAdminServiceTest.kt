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
import com.rubp.whattoeat.server.feature.stall.model.CreateStallRequest
import com.rubp.whattoeat.server.feature.stall.model.RenameStallRequest
import com.rubp.whattoeat.server.feature.stall.model.UpdateStallRequest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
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

        val response = service.createStall(CreateStallRequest(3, "面馆", 30L))

        assertEquals(50L, response.id)
        assertEquals(30L, response.locationId)
        assertFalse(response.active)
        verify(locations, only()).findLocationNameById(30L)
        verify(audit).record(AuditOperation.CREATE, AuditResourceType.STALL, 50L, "audit.stall.create", "面馆", "一楼", 3)
    }

    @Test
    fun createStall_shouldRejectMissingLocationBeforeSavingOrAuditing() {
        assertThrows(LocationUnavailableException::class.java) {
            service.createStall(CreateStallRequest(3, "面馆", 30L))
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
    fun updateStall_shouldAuditTheNewLocationName() {
        `when`(stalls.existsById(50L)).thenReturn(true)
        `when`(locations.findLocationNameById(31L)).thenReturn("二楼")
        `when`(stalls.updateById(50L, null, null, 31L)).thenReturn(1)

        service.updateStall(50L, UpdateStallRequest(locationId = 31L))

        verify(locations, only()).findLocationNameById(31L)
        verify(audit).record(AuditOperation.UPDATE, AuditResourceType.STALL, 50L, "audit.stall.update", "-", "-", "二楼")
    }
}
