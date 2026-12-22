package com.rubp.whattoeat.server.feature.moderation.service

import com.rubp.whattoeat.server.feature.account.model.AccountBrief
import com.rubp.whattoeat.server.feature.account.service.AccountService
import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import com.rubp.whattoeat.server.feature.audit.service.AdminAuditService
import com.rubp.whattoeat.server.feature.moderation.data.ModerationEntry
import com.rubp.whattoeat.server.feature.moderation.data.ModerationRepository
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus
import com.rubp.whattoeat.server.feature.moderation.model.ModerationRejectRequest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.only
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ModerationAdminServiceTest {

    private val repository = mock(ModerationRepository::class.java)
    private val accountService = mock(AccountService::class.java)
    private val adminAuditService = mock(AdminAuditService::class.java)
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private val handler = mock(ModerationHandler::class.java).apply {
        `when`(resourceType).thenReturn(ModerationResourceType.STALL)
    }
    private val dismissHandler = mock(ModerationDismissHandler::class.java).apply {
        `when`(resourceType).thenReturn(ModerationResourceType.RATING)
    }
    private val service = ModerationAdminService(
        repository,
        accountService,
        adminAuditService,
        JsonMapper.builder().build(),
        Clock.fixed(now, ZoneOffset.UTC),
        listOf(handler),
        listOf(dismissHandler)
    )

    @Test
    fun listModerations_shouldReturnFilteredPageAndTotal() {
        val status = ModerationStatus.PENDING
        val resourceType = ModerationResourceType.DISH
        val entry = ModerationEntry(
            id = 7L,
            status = status,
            operation = ModerationOperation.CREATE,
            resourceType = resourceType,
            payload = """{"name":"东坡肉","stallId":12}""",
            submitterId = 123L,
            createdAt = Instant.EPOCH
        )
        `when`(repository.countAll(status, resourceType)).thenReturn(21L)
        `when`(repository.findPage(status, resourceType, 20, 20)).thenReturn(listOf(entry))
        `when`(accountService.findNicknamesByIds(listOf(123L))).thenReturn(mapOf(123L to "提交人"))

        val result = service.listModerations(status, resourceType, 1, 20)

        assertEquals(1, result.page)
        assertEquals(20, result.size)
        assertEquals(21L, result.total)
        assertEquals(2, result.totalPages)
        val item = result.items.single()
        assertEquals(7L, item.id)
        assertEquals(AccountBrief(123L, "提交人"), item.submitter)
        assertNull(item.moderator)
    }

    @Test
    fun listModerations_shouldLookUpSubmittersAndModeratorsTogether() {
        val entries = listOf(approvedEntry(7L, 123L, 456L), approvedEntry(8L, 124L, 457L))
        val ids = listOf(123L, 456L, 124L, 457L)
        `when`(repository.countAll(null, null)).thenReturn(3L)
        `when`(repository.findPage(null, null, 2, 0)).thenReturn(entries)
        `when`(accountService.findNicknamesByIds(ids)).thenReturn(
            mapOf(123L to "提交人甲", 124L to "提交人乙", 456L to "审核人甲", 457L to "审核人乙")
        )

        val items = service.listModerations(null, null, 0, 2).items

        verify(accountService, only()).findNicknamesByIds(ids)
        assertEquals(
            listOf(AccountBrief(123L, "提交人甲"), AccountBrief(124L, "提交人乙")),
            items.map { it.submitter }
        )
        assertEquals(
            listOf(AccountBrief(456L, "审核人甲"), AccountBrief(457L, "审核人乙")),
            items.map { it.moderator }
        )
    }

    @ParameterizedTest
    @ValueSource(longs = [123L, 456L])
    fun listModerations_shouldFailWhenSubmitterOrModeratorIsMissing(missingId: Long) {
        val nicknames = mapOf(123L to "提交人", 456L to "审核人") - missingId
        `when`(repository.countAll(null, null)).thenReturn(1L)
        `when`(repository.findPage(null, null, 20, 0)).thenReturn(listOf(approvedEntry(7L, 123L, 456L)))
        `when`(accountService.findNicknamesByIds(listOf(123L, 456L))).thenReturn(nicknames)

        assertThrows(NoSuchElementException::class.java) { service.listModerations(null, null, 0, 20) }
    }

    @Test
    fun listModerations_shouldSkipFetchingItemsPastLastPage() {
        `when`(repository.countAll(null, null)).thenReturn(20L)

        val result = service.listModerations(null, null, 1, 20)

        assertTrue(result.items.isEmpty())
        assertEquals(20L, result.total)
        verify(repository).countAll(null, null)
        verifyNoMoreInteractions(repository)
        verifyNoInteractions(accountService)
    }

    @Test
    fun approveModeration_shouldApplyHandlerAndAuditCreatedResource() {
        val payload = """{"slots":[3,7],"name":"Noodle Stall","locationId":"30"}"""
        val entry = ModerationEntry(
            id = 40L,
            operation = ModerationOperation.CREATE,
            resourceType = ModerationResourceType.STALL,
            payload = payload,
            submitterId = 10L,
            createdAt = Instant.EPOCH
        )
        `when`(repository.findByIdForUpdate(40L)).thenReturn(entry)
        `when`(handler.apply(ModerationOperation.CREATE, null, 10L, Instant.EPOCH, payload)).thenReturn(50L)

        service.approveModeration(20L, 40L)

        assertEquals(ModerationStatus.APPROVED, entry.status)
        assertEquals(50L, entry.resourceId)
        assertEquals(10L, entry.submitterId)
        assertEquals(20L, entry.moderatorId)
        assertEquals(now, entry.moderatedAt)
        verifyNoInteractions(accountService)
        val order = inOrder(handler, adminAuditService)
        order.verify(handler).apply(ModerationOperation.CREATE, null, 10L, Instant.EPOCH, payload)
        order.verify(adminAuditService).record(
            AuditOperation.APPROVE, AuditResourceType.STALL, 50L, "audit.moderation.approve", 40L
        )
    }

    @Test
    fun rejectModeration_shouldNotifyDismissHandlerAfterAudit() {
        val submitterId = 123L
        val moderatorId = 456L
        val moderationId = 7L
        val payload = """{"stallId":12}"""
        val reason = "内容不符合要求"
        val entry = ModerationEntry(
            id = moderationId,
            operation = ModerationOperation.CREATE,
            resourceType = ModerationResourceType.RATING,
            payload = payload,
            submitterId = submitterId,
            createdAt = Instant.EPOCH
        )
        `when`(repository.findByIdForUpdate(moderationId)).thenReturn(entry)

        service.rejectModeration(moderatorId, moderationId, ModerationRejectRequest(reason))

        assertEquals(ModerationStatus.REJECTED, entry.status)
        assertEquals(moderatorId, entry.moderatorId)
        verifyNoInteractions(accountService)
        val inOrder = inOrder(adminAuditService, dismissHandler)
        inOrder.verify(adminAuditService).record(
            AuditOperation.REJECT,
            AuditResourceType.RATING,
            null,
            "audit.moderation.reject_with_reason",
            moderationId,
            reason
        )
        inOrder.verify(dismissHandler).onDismissed(submitterId, Instant.EPOCH, payload)
    }

    private fun approvedEntry(id: Long, submitterId: Long, moderatorId: Long) = ModerationEntry(
        id = id,
        status = ModerationStatus.APPROVED,
        operation = ModerationOperation.CREATE,
        resourceType = ModerationResourceType.DISH,
        resourceId = id,
        payload = "{}",
        submitterId = submitterId,
        moderatorId = moderatorId,
        createdAt = Instant.EPOCH,
        moderatedAt = Instant.EPOCH
    )
}
