package com.rubp.whattoeat.server.feature.moderation.service

import com.rubp.whattoeat.server.core.model.PageResponse
import com.rubp.whattoeat.server.feature.account.model.AccountBrief
import com.rubp.whattoeat.server.feature.account.service.AccountService
import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.service.AdminAuditService
import com.rubp.whattoeat.server.feature.moderation.data.ModerationRepository
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus
import com.rubp.whattoeat.server.feature.moderation.exception.ModerationNotFoundException
import com.rubp.whattoeat.server.feature.moderation.exception.ModerationNotPendingException
import com.rubp.whattoeat.server.feature.moderation.model.ModerationAdminResponse
import com.rubp.whattoeat.server.feature.moderation.model.ModerationRejectRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant

@Service
class ModerationAdminService(
    private val moderationRepository: ModerationRepository,
    private val accountService: AccountService,
    private val adminAuditService: AdminAuditService,
    private val jsonMapper: JsonMapper,
    private val clock: Clock,
    handlers: List<ModerationHandler>,
    dismissHandlers: List<ModerationDismissHandler>
) {

    private val handlerMap = handlers.associateBy { it.resourceType }
    private val dismissHandlerMap = dismissHandlers.associateBy { it.resourceType }

    init {
        require(handlerMap.size == handlers.size) {
            val duplicates = handlers.groupingBy { it.resourceType }.eachCount().filterValues { it > 1 }.keys
            "Duplicate ModerationHandler registered for resource types: $duplicates"
        }
        require(dismissHandlerMap.size == dismissHandlers.size) {
            val duplicates = dismissHandlers.groupingBy { it.resourceType }.eachCount().filterValues { it > 1 }.keys
            "Duplicate ModerationDismissHandler registered for resource types: $duplicates"
        }
    }

    @Transactional(readOnly = true)
    fun listModerations(
        status: ModerationStatus?,
        resourceType: ModerationResourceType?,
        page: Int,
        size: Int,
    ): PageResponse<ModerationAdminResponse> {
        val total = moderationRepository.countAll(status, resourceType)
        val offset = page.toLong() * size
        if (total == 0L || offset >= total || offset > Int.MAX_VALUE) {
            return PageResponse(emptyList(), page, size, total)
        }

        val entries = moderationRepository.findPage(status, resourceType, size, offset.toInt())
        val accountIds = entries.flatMap { listOfNotNull(it.submitterId, it.moderatorId) }
        val nicknames = accountService.findNicknamesByIds(accountIds)
        fun accountBrief(id: Long) = AccountBrief(id, nicknames.getValue(id))

        val items = entries.map { entry ->
            ModerationAdminResponse(
                entry.id,
                entry.status,
                entry.operation,
                entry.resourceType,
                entry.resourceId,
                jsonMapper.readTree(entry.payload),
                entry.rejectReason,
                accountBrief(entry.submitterId),
                entry.moderatorId?.let(::accountBrief),
                entry.createdAt,
                entry.moderatedAt
            )
        }
        return PageResponse(items, page, size, total)
    }

    @Transactional
    fun approveModeration(moderatorId: Long, moderationId: Long) {
        val moderation = moderationRepository.findByIdForUpdate(moderationId) ?: throw ModerationNotFoundException()
        if (moderation.status != ModerationStatus.PENDING) throw ModerationNotPendingException()
        val handler = handlerMap[moderation.resourceType] ?: error("No ModerationHandler registered for ${moderation.resourceType}")
        val resourceId = handler.apply(
            moderation.operation,
            moderation.resourceId,
            moderation.submitterId,
            moderation.createdAt,
            moderation.payload
        )

        moderation.status = ModerationStatus.APPROVED
        moderation.resourceId = resourceId
        moderation.moderatorId = moderatorId
        moderation.moderatedAt = Instant.now(clock)

        adminAuditService.record(
            AuditOperation.APPROVE,
            moderation.resourceType.auditResourceType,
            resourceId,
            "audit.moderation.approve",
            moderation.id
        )
    }

    @Transactional
    fun rejectModeration(moderatorId: Long, moderationId: Long, request: ModerationRejectRequest) {
        val moderation = moderationRepository.findByIdForUpdate(moderationId) ?: throw ModerationNotFoundException()
        if (moderation.status != ModerationStatus.PENDING) throw ModerationNotPendingException()

        moderation.status = ModerationStatus.REJECTED
        moderation.rejectReason = request.reason
        moderation.moderatorId = moderatorId
        moderation.moderatedAt = Instant.now(clock)

        val reason = request.reason
        if (reason != null) {
            adminAuditService.record(
                AuditOperation.REJECT,
                moderation.resourceType.auditResourceType,
                moderation.resourceId,
                "audit.moderation.reject_with_reason",
                moderation.id,
                reason
            )
        } else {
            adminAuditService.record(
                AuditOperation.REJECT,
                moderation.resourceType.auditResourceType,
                moderation.resourceId,
                "audit.moderation.reject",
                moderation.id
            )
        }

        dismissHandlerMap[moderation.resourceType]?.onDismissed(
            submitterId = moderation.submitterId,
            createdAt = moderation.createdAt,
            payloadJson = moderation.payload
        )
    }
}
