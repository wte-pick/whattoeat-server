package com.rubp.whattoeat.server.feature.stall.service

import com.rubp.whattoeat.server.feature.account.service.AccountService
import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import com.rubp.whattoeat.server.feature.audit.service.AdminAuditService
import com.rubp.whattoeat.server.feature.location.service.LocationService
import com.rubp.whattoeat.server.feature.moderation.data.ModerationEntry
import com.rubp.whattoeat.server.feature.moderation.data.ModerationRepository
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus
import com.rubp.whattoeat.server.feature.moderation.service.ModerationAdminService
import com.rubp.whattoeat.server.feature.moderation.service.ModerationService
import com.rubp.whattoeat.server.feature.stall.data.StallCategoryRepository
import com.rubp.whattoeat.server.feature.stall.data.StallEntry
import com.rubp.whattoeat.server.feature.stall.data.StallRepository
import com.rubp.whattoeat.server.feature.stall.model.CreateStallRequest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import tools.jackson.databind.json.JsonMapper
import java.time.Clock

class StallModerationTest {
    @Test
    fun approveModeration_shouldCreateInactiveStallOnlyAfterApproval() {
        val stalls = mock(StallRepository::class.java)
        val locationService = mock(LocationService::class.java)
        val accounts = mock(AccountService::class.java)
        val moderations = mock(ModerationRepository::class.java)
        val audit = mock(AdminAuditService::class.java)
        val mapper = JsonMapper.builder().findAndAddModules().build()
        val clock = Clock.systemUTC()
        val moderationService = ModerationService(moderations, mapper, clock, emptyList())
        val service = StallService(stalls, mock(StallCategoryRepository::class.java), locationService, moderationService)
        val handler = StallModerationHandler(service, mapper)
        val adminService = ModerationAdminService(
            moderations, accounts, audit, mapper, clock, listOf(handler), emptyList()
        )

        `when`(locationService.findLocationNameById(30L)).thenReturn("一楼")
        `when`(moderations.save(any(ModerationEntry::class.java))).thenAnswer {
            it.getArgument<ModerationEntry>(0).apply { id = 40L }
        }
        `when`(stalls.save(any(StallEntry::class.java))).thenAnswer {
            it.getArgument<StallEntry>(0).apply { id = 50L }
        }

        val response = service.submitStall(10L, CreateStallRequest(3, " Noodle Stall ", 30L))

        assertEquals(40L, response.id)
        assertEquals(ModerationStatus.PENDING, response.status)
        assertEquals(ModerationOperation.CREATE, response.operation)
        assertEquals(ModerationResourceType.STALL, response.resourceType)
        assertNull(response.resourceId)
        verify(locationService).findLocationNameById(30L)
        verifyNoInteractions(stalls, audit)

        val moderation = ArgumentCaptor.forClass(ModerationEntry::class.java)
        verify(moderations).save(moderation.capture())
        `when`(moderations.findByIdForUpdate(response.id)).thenReturn(moderation.value)

        adminService.approveModeration(20L, response.id)

        val stall = ArgumentCaptor.forClass(StallEntry::class.java)
        verify(locationService, times(2)).findLocationNameById(30L)
        verify(stalls).save(stall.capture())
        assertEquals("Noodle Stall", stall.value.name)
        assertEquals(3, stall.value.slot)
        assertEquals(30L, stall.value.locationId)
        assertFalse(stall.value.active)
        assertEquals(ModerationStatus.APPROVED, moderation.value.status)
        assertEquals(50L, moderation.value.resourceId)
        assertEquals(10L, moderation.value.submitterId)
        assertEquals(20L, moderation.value.moderatorId)
        verifyNoInteractions(accounts)
        verify(audit).record(AuditOperation.APPROVE, AuditResourceType.STALL, 50L, "audit.moderation.approve", 40L)
    }
}
