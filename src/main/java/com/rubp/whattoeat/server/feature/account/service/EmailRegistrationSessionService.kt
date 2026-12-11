package com.rubp.whattoeat.server.feature.account.service

import com.rubp.whattoeat.server.core.codec.Base64UrlCodec
import com.rubp.whattoeat.server.core.crypto.RandomCodeGenerator
import com.rubp.whattoeat.server.feature.account.data.EmailRegistrationSessionEntry
import com.rubp.whattoeat.server.feature.account.data.EmailRegistrationSessionRepository
import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto
import com.rubp.whattoeat.server.feature.account.domain.EmailVerificationCodeGenerator
import com.rubp.whattoeat.server.feature.account.domain.VerificationCodeHmac
import com.rubp.whattoeat.server.feature.account.exception.EmailAlreadyRegisteredException
import com.rubp.whattoeat.server.feature.account.exception.InvalidRegistrationSessionException
import com.rubp.whattoeat.server.feature.account.exception.InvalidVerificationCodeException
import com.rubp.whattoeat.server.feature.invitation.data.InvitationEntry
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Duration
import java.time.Instant

@Service
class EmailRegistrationSessionService(
    private val clock: Clock,
    private val emailRegistrationSessionRepository: EmailRegistrationSessionRepository,
    private val emailCooldownService: EmailCooldownService,
    private val emailCrypto: EmailCrypto,
    private val verificationCodeHmac: VerificationCodeHmac,
    private val verificationEmailSender: VerificationEmailSender,
    private val accountService: AccountService,
    @param:Value($$"${account.email.verification-ttl}") private val verificationTtl: Duration
) {

    fun startSession(invitation: InvitationEntry, rawEmail: String): ByteArray {
        val email = rawEmail.trim { Character.isWhitespace(it) }
        val emailHmac = emailCrypto.hmac(email)
        emailCooldownService.startCooldown(emailHmac)

        val sessionCode = RandomCodeGenerator.generate()
        val verificationCode = EmailVerificationCodeGenerator.generate().toString()
        val emailCiphertext = emailCrypto.encrypt(email)
        val codeHmac = verificationCodeHmac.compute(sessionCode, verificationCode)

        verificationEmailSender.sendVerificationCode(email, verificationCode)
        val expiresAt = Instant.now(clock).plus(verificationTtl)
        emailRegistrationSessionRepository.save(
            EmailRegistrationSessionEntry(
                sessionCode,
                invitation,
                emailCiphertext,
                emailHmac,
                codeHmac,
                expiresAt
            )
        )
        return sessionCode
    }

    @Transactional
    fun verifySession(sessionCode: String, verificationCode: String) {
        val session = findValidSession(sessionCode)
        val codeMatches = verificationCodeHmac.verify(
            session.sessionCode,
            verificationCode,
            session.verificationCodeHmac
        )
        if (!codeMatches) {
            throw InvalidVerificationCodeException()
        }
        if (accountService.isEmailRegistered(session.emailHmac)) {
            throw EmailAlreadyRegisteredException()
        }
        session.markVerified()
    }

    fun findVerifiedSession(sessionCode: String): EmailRegistrationSessionEntry {
        val session = findValidSession(sessionCode)
        if (!session.isVerified) {
            throw InvalidVerificationCodeException()
        }
        return session
    }

    private fun findValidSession(sessionCode: String): EmailRegistrationSessionEntry {
        val code = try {
            Base64UrlCodec.decode(sessionCode)
        } catch (_: IllegalArgumentException) {
            throw InvalidRegistrationSessionException()
        }

        val session = emailRegistrationSessionRepository.findById(code)
            .orElseThrow(::InvalidRegistrationSessionException)
        if (!session.registrationExpiresAt.isAfter(Instant.now(clock))) {
            throw InvalidRegistrationSessionException()
        }
        return session
    }
}
