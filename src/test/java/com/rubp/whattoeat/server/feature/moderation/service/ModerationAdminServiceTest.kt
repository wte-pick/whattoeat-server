package com.rubp.whattoeat.server.feature.moderation.service

import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoMoreInteractions
import org.mockito.Mockito.`when`
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant

class ModerationAdminServiceTest {

    private val repository = mock(ModerationRepository::class.java)
    private val accountRepository = mock(AccountRepository::class.java)
    private val adminAuditService = mock(AdminAuditService::class.java)
    private val dismissHandler = mock(ModerationDismissHandler::class.java).apply {
        `when`(resourceType).thenReturn(ModerationResourceType.RATING)
    }
    private val service = ModerationAdminService(
        repository,
        accountRepository,
        adminAuditService,
        JsonMapper.builder().build(),
        Clock.systemUTC(),
        emptyList(),
        listOf(dismissHandler)
    )

    @Test
    fun listModerations_shouldReturnFilteredPageAndTotal() {
        val status = ModerationStatus.PENDING
        val resourceType = ModerationResourceType.DISH
        val submitter = mock(AccountEntry::class.java)
        `when`(submitter.id).thenReturn(123L)
        `when`(submitter.username).thenReturn("提交人")
        val entry = ModerationEntry(
            id = 7L,
            status = status,
            operation = ModerationOperation.CREATE,
            resourceType = resourceType,
            payload = """{"name":"东坡肉","stallId":12}""",
            submitter = submitter,
            createdAt = Instant.EPOCH
        )
        `when`(repository.countAll(status, resourceType)).thenReturn(21L)
        `when`(repository.findPage(status, resourceType, 20, 20)).thenReturn(listOf(entry))

        val result = service.listModerations(status, resourceType, 1, 20)

        assertEquals(1, result.page)
        assertEquals(20, result.size)
        assertEquals(21L, result.total)
        assertEquals(2, result.totalPages)
        assertEquals(7L, result.items.single().id)
        assertEquals("提交人", result.items.single().submitterName)
    }

    @Test
    fun listModerations_shouldSkipFetchingItemsPastLastPage() {
        `when`(repository.countAll(null, null)).thenReturn(20L)

        val result = service.listModerations(null, null, 1, 20)

        assertTrue(result.items.isEmpty())
        assertEquals(20L, result.total)
        verify(repository).countAll(null, null)
        verifyNoMoreInteractions(repository)
    }

    @Test
    fun rejectModeration_shouldNotifyDismissHandlerAfterAudit() {
        val submitterId = 123L
        val moderatorId = 456L
        val moderationId = 7L
        val payload = """{"stallId":12}"""
        val reason = "内容不符合要求"
        val submitter = mock(AccountEntry::class.java)
        val moderator = mock(AccountEntry::class.java)
        `when`(submitter.id).thenReturn(submitterId)
        `when`(accountRepository.getReferenceById(moderatorId)).thenReturn(moderator)
        val entry = ModerationEntry(
            id = moderationId,
            operation = ModerationOperation.CREATE,
            resourceType = ModerationResourceType.RATING,
            payload = payload,
            submitter = submitter,
            createdAt = Instant.EPOCH
        )
        `when`(repository.findByIdForUpdate(moderationId)).thenReturn(entry)

        service.rejectModeration(moderatorId, moderationId, ModerationRejectRequest(reason))

        assertEquals(ModerationStatus.REJECTED, entry.status)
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
}
