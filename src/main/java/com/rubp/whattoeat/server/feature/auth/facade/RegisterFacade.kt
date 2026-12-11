package com.rubp.whattoeat.server.feature.auth.facade

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.feature.account.service.AccountService
import com.rubp.whattoeat.server.feature.account.service.EmailRegistrationSessionService
import com.rubp.whattoeat.server.feature.auth.model.CompleteRegistrationRequest
import com.rubp.whattoeat.server.feature.auth.model.CompleteRegistrationResponse
import com.rubp.whattoeat.server.feature.auth.model.StartEmailRegistrationRequest
import com.rubp.whattoeat.server.feature.auth.model.StartRegistrationResponse
import com.rubp.whattoeat.server.feature.auth.model.VerifyRegistrationRequest
import com.rubp.whattoeat.server.feature.auth.service.SessionTokenService
import com.rubp.whattoeat.server.feature.invitation.exception.InvalidInvitationCodeException
import com.rubp.whattoeat.server.feature.invitation.service.InvitationService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class RegisterFacade(
    private val invitationService: InvitationService,
    private val emailRegistrationSessionService: EmailRegistrationSessionService,
    private val accountService: AccountService,
    private val sessionTokenService: SessionTokenService
) {

    fun startRegistration(request: StartEmailRegistrationRequest): StartRegistrationResponse {
        val invitation = invitationService.findValidInvitation(request.invitationCode())
        val sessionCode = emailRegistrationSessionService.startSession(invitation, request.email())
        return StartRegistrationResponse(Base64UrlCodec.encode(sessionCode))
    }

    fun verifyRegistration(request: VerifyRegistrationRequest) {
        emailRegistrationSessionService.verifySession(request.sessionCode(), request.verificationCode())
    }

    @Transactional
    fun completeRegistration(request: CompleteRegistrationRequest): CompleteRegistrationResponse {
        val session = emailRegistrationSessionService.findVerifiedSession(request.sessionCode())
        if (!invitationService.consumeInvitation(session.invitation.code)) {
            throw InvalidInvitationCodeException()
        }

        val savedAccount = accountService.createActiveAccount(
            username = request.username(),
            rawPassword = request.password(),
            emailCiphertext = session.emailCiphertext,
            emailHmac = session.emailHmac
        )
        val tokens = sessionTokenService.issueTokenPair(savedAccount)
        return CompleteRegistrationResponse(tokens.accessToken(), tokens.refreshToken())
    }
}
