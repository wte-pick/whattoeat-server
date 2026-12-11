package com.rubp.whattoeat.server.feature.invitation.service

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.feature.invitation.data.InvitationEntry
import com.rubp.whattoeat.server.feature.invitation.data.InvitationRepository
import com.rubp.whattoeat.server.feature.invitation.exception.InvalidInvitationCodeException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant

@Service
class InvitationService(
    private val invitationRepository: InvitationRepository,
    private val clock: Clock
) {

    fun findValidInvitation(invitationCode: String): InvitationEntry {
        val code = try {
            Base64UrlCodec.decode(invitationCode)
        } catch (_: IllegalArgumentException) {
            throw InvalidInvitationCodeException()
        }
        return invitationRepository.findByCodeAndExpiresAtAfter(code, Instant.now(clock))
            .orElseThrow(::InvalidInvitationCodeException)
    }

    @Transactional(propagation = Propagation.MANDATORY)
    fun consumeInvitation(invitationCode: ByteArray): Boolean {
        return invitationRepository.deleteValidInvitation(invitationCode, Instant.now(clock)) == 1
    }
}
