package com.rubp.whattoeat.server.feature.auth.service

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.core.crypto.RandomCodeGenerator
import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.account.service.AccountService
import com.rubp.whattoeat.server.feature.auth.data.EmailRateLimitRepository
import com.rubp.whattoeat.server.feature.auth.data.EmailRegistrationSessionEntry
import com.rubp.whattoeat.server.feature.auth.data.EmailRegistrationSessionRepository
import com.rubp.whattoeat.server.feature.auth.domain.EmailVerificationCodeGenerator
import com.rubp.whattoeat.server.feature.auth.domain.VerificationCodeHmac
import com.rubp.whattoeat.server.feature.auth.exception.EmailCooldownException
import com.rubp.whattoeat.server.feature.auth.exception.EmailDailyLimitExceededException
import com.rubp.whattoeat.server.feature.auth.exception.InvalidRegistrationSessionException
import com.rubp.whattoeat.server.feature.auth.exception.InvalidVerificationCodeException
import com.rubp.whattoeat.server.feature.auth.exception.RegistrationSessionNotVerifiedException
import com.rubp.whattoeat.server.feature.auth.model.CompleteRegistrationRequest
import com.rubp.whattoeat.server.feature.auth.model.CompleteRegistrationResponse
import com.rubp.whattoeat.server.feature.auth.model.StartEmailRegistrationRequest
import com.rubp.whattoeat.server.feature.auth.model.StartRegistrationResponse
import com.rubp.whattoeat.server.feature.auth.model.VerifyRegistrationRequest
import com.rubp.whattoeat.server.feature.invitation.exception.InvalidInvitationCodeException
import com.rubp.whattoeat.server.feature.invitation.service.InvitationService
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.time.Instant

@Service
class RegisterService(
    private val clock: Clock,
    private val accountService: AccountService,
    private val invitationService: InvitationService,
    private val emailRateLimitRepository: EmailRateLimitRepository,
    private val emailCrypto: EmailCrypto,
    private val verificationCodeHmac: VerificationCodeHmac,
    private val emailVerificationCodeSender: EmailVerificationCodeSender,
    private val emailRegistrationSessionRepository: EmailRegistrationSessionRepository,
    private val passwordEncoder: PasswordEncoder,
    private val sessionTokenService: SessionTokenService,
    @param:Value($$"${auth.register.verification-ttl}") private val verificationTtl: Duration
) {
    private val log = LoggerFactory.getLogger(RegisterService::class.java)

    init {
        require(verificationTtl.isPositive) {
            "AUTH_REGISTER_VERIFICATION_TTL must be > 0"
        }
    }

    fun startRegistration(request: StartEmailRegistrationRequest): StartRegistrationResponse {
        val invitationId = invitationService.requireValidInvitationId(request.invitationCode)

        val email = request.email.trim()
        val emailHmac = emailCrypto.hmac(email)

        if (!emailRateLimitRepository.tryStartCooldown(emailHmac)) {
            throw EmailCooldownException()
        }
        if (!emailRateLimitRepository.tryConsumeDailyLimit(emailHmac)
            || !emailRateLimitRepository.tryConsumeGlobalDailyLimit()) {
            throw EmailDailyLimitExceededException()
        }

        val sessionCode = RandomCodeGenerator.generate()
        val verificationCode = EmailVerificationCodeGenerator.generate().toString()
        val emailCiphertext = emailCrypto.encrypt(email)
        val codeHmac = verificationCodeHmac.computeForRegistration(sessionCode, verificationCode)

        emailVerificationCodeSender.sendVerificationCode(email, verificationCode, verificationTtl)
        val expiresAt = Instant.now(clock).plus(verificationTtl)
        val session = EmailRegistrationSessionEntry(
            sessionCode, invitationId, emailCiphertext, emailHmac, codeHmac, expiresAt
        )
        emailRegistrationSessionRepository.save(session)
        return StartRegistrationResponse(Base64UrlCodec.encode(sessionCode))
    }

    @Transactional
    fun verifyRegistration(request: VerifyRegistrationRequest) {
        val session = findValidSession(request.sessionCode)
        val valid = verificationCodeHmac.verifyForRegistration(
            session.sessionCode, request.verificationCode, session.verificationCodeHmac
        )
        if (!valid) {
            throw InvalidVerificationCodeException()
        }

        accountService.requireEmailAvailable(session.emailHmac)
        session.markVerified()
    }

    @Transactional
    fun completeRegistration(request: CompleteRegistrationRequest): CompleteRegistrationResponse {
        val session = findValidSession(request.sessionCode)
        if (!session.isVerified) {
            throw RegistrationSessionNotVerifiedException()
        }

        val passwordHash = checkNotNull(passwordEncoder.encode(request.password))
        val createdAt = Instant.now(clock)

        if (!invitationService.consumeInvitation(session.invitationId)) {
            throw InvalidInvitationCodeException()
        }
        val accountId = accountService.createRegisteredAccount(
            request.nickname, passwordHash, session.emailCiphertext, session.emailHmac, createdAt
        )

        val tokens = sessionTokenService.issueTokenPair(accountId, Role.USER)
        return CompleteRegistrationResponse(tokens.accessToken, tokens.refreshToken)
    }

    private fun findValidSession(sessionCode: String): EmailRegistrationSessionEntry {
        val code = try {
            Base64UrlCodec.decode(sessionCode)
        } catch (_: IllegalArgumentException) {
            throw InvalidRegistrationSessionException()
        }

        val session = emailRegistrationSessionRepository.findById(code)
            .orElseThrow(::InvalidRegistrationSessionException)
        if (session.expiresAt <= Instant.now(clock)) {
            throw InvalidRegistrationSessionException()
        }
        return session
    }

    @Scheduled(fixedDelayString = $$"${auth.register.verification-cleanup-interval}")
    @Transactional
    fun cleanupExpiredSessions() {
        val deletedCount = emailRegistrationSessionRepository.deleteExpired(Instant.now(clock))
        if (deletedCount > 0) {
            log.info("Deleted {} expired email registration sessions", deletedCount)
        }
    }
}
