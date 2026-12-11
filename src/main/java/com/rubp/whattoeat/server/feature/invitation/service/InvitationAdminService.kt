package com.rubp.whattoeat.server.feature.invitation.service

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.core.crypto.RandomCodeGenerator
import com.rubp.whattoeat.server.feature.audit.domain.AuditOperation
import com.rubp.whattoeat.server.feature.audit.domain.AuditResourceType
import com.rubp.whattoeat.server.feature.audit.service.AdminAuditService
import com.rubp.whattoeat.server.feature.invitation.data.InvitationEntry
import com.rubp.whattoeat.server.feature.invitation.data.InvitationRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.time.Instant

@Service
class InvitationAdminService(
    private val invitationRepository: InvitationRepository,
    private val adminAuditService: AdminAuditService,
    private val clock: Clock,
    @Value($$"${invitation.ttl}") ttl: Duration?
) {

    private val ttl: Duration

    init {
        require(ttl != null && ttl.isPositive) { "Invitation code TTL must be greater than zero" }
        this.ttl = ttl
    }

    @Transactional
    fun createInvitation(): String {
        val expiresAt = Instant.now(clock).plus(ttl)
        val code = RandomCodeGenerator.generate()

        val savedInvitation = invitationRepository.save(InvitationEntry(code, expiresAt))
        val encodedCode = Base64UrlCodec.encode(code)

        adminAuditService.record(
            AuditOperation.CREATE,
            AuditResourceType.INVITATION,
            savedInvitation.id,
            "audit.invitation.create",
            savedInvitation.id,
            encodedCode.take(MASKED_PREFIX_LENGTH) + "****"
        )

        return encodedCode
    }

    @Scheduled(fixedDelayString = $$"${invitation.cleanup-interval}")
    @Transactional
    fun cleanupExpiredInvitations() {
        val deletedCount = invitationRepository.deleteExpiredInvitations(Instant.now(clock))
        if (deletedCount > 0) {
            log.info("Deleted {} expired invitation codes", deletedCount)
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(InvitationAdminService::class.java)
        private const val MASKED_PREFIX_LENGTH = 4
    }
}
