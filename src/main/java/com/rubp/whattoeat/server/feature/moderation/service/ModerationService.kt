package com.rubp.whattoeat.server.feature.moderation.service

import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.moderation.data.ModerationEntry
import com.rubp.whattoeat.server.feature.moderation.data.ModerationRepository
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationOperation
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationPayload
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationResourceType
import com.rubp.whattoeat.server.feature.moderation.domain.ModerationStatus
import com.rubp.whattoeat.server.feature.moderation.exception.ModerationNotFoundException
import com.rubp.whattoeat.server.feature.moderation.exception.ModerationNotPendingException
import com.rubp.whattoeat.server.feature.moderation.model.ModerationResponse
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Clock
import java.time.Instant

@Service
class ModerationService(
    private val moderationRepository: ModerationRepository,
    private val accountRepository: AccountRepository,
    private val jsonMapper: JsonMapper,
    private val clock: Clock,
    dismissHandlers: List<ModerationDismissHandler>
) {
    private val dismissHandlerMap = dismissHandlers.associateBy { it.resourceType }

    init {
        require(dismissHandlerMap.size == dismissHandlers.size) {
            val duplicates = dismissHandlers.groupingBy { it.resourceType }.eachCount().filterValues { it > 1 }.keys
            "Duplicate ModerationDismissHandler registered for resource types: $duplicates"
        }
    }

    fun listModerations(submitterId: Long): List<ModerationResponse> {
        return moderationRepository.findAllBySubmitterId(submitterId).map {
            ModerationResponse(
                it.id,
                it.status,
                it.operation,
                it.resourceType,
                it.resourceId,
                jsonMapper.readTree(it.payload),
                it.rejectReason,
                it.createdAt,
                it.moderatedAt
            )
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    fun submitModeration(
        submitterId: Long,
        operation: ModerationOperation,
        resourceType: ModerationResourceType,
        payload: ModerationPayload,
        resourceId: Long? = null
    ): ModerationResponse = submitModeration(
        submitterId,
        operation,
        resourceType,
        payload,
        resourceId,
        createdAt = Instant.now(clock)
    )

    @Transactional(propagation = Propagation.MANDATORY)
    fun submitModeration(
        submitterId: Long,
        operation: ModerationOperation,
        resourceType: ModerationResourceType,
        payload: ModerationPayload,
        resourceId: Long? = null,
        createdAt: Instant
    ): ModerationResponse {
        when (operation) {
            ModerationOperation.CREATE -> require(resourceId == null) { "resourceId must be null for CREATE" }
            ModerationOperation.UPDATE -> require(resourceId != null) { "resourceId must not be null for UPDATE" }
        }

        val submitter = accountRepository.getReferenceById(submitterId)
        val payloadNode = jsonMapper.valueToTree<JsonNode>(payload)

        val moderation = moderationRepository.save(
            ModerationEntry(
                status = ModerationStatus.PENDING,
                operation = operation,
                resourceType = resourceType,
                resourceId = resourceId,
                payload = jsonMapper.writeValueAsString(payloadNode),
                submitter = submitter,
                createdAt = createdAt
            )
        )

        return ModerationResponse(
            moderation.id,
            moderation.status,
            moderation.operation,
            moderation.resourceType,
            moderation.resourceId,
            payloadNode,
            moderation.rejectReason,
            moderation.createdAt,
            moderation.moderatedAt
        )
    }

    @Transactional
    fun cancelModeration(
        submitterId: Long,
        moderationId: Long
    ) {
        val moderation = moderationRepository.findByIdForUpdate(moderationId) ?: throw ModerationNotFoundException()
        if (moderation.submitter.id != submitterId) throw ModerationNotFoundException()
        if (moderation.status != ModerationStatus.PENDING) throw ModerationNotPendingException()

        moderationRepository.deleteById(moderationId)
        dismissHandlerMap[moderation.resourceType]?.onDismissed(
            submitterId = submitterId,
            createdAt = moderation.createdAt,
            payloadJson = moderation.payload
        )
    }
}
