package com.rubp.whattoeat.server.feature.auth.service

import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto
import com.rubp.whattoeat.server.feature.account.service.AccountService
import com.rubp.whattoeat.server.feature.auth.data.EmailRateLimitRepository
import com.rubp.whattoeat.server.feature.auth.data.EmailRegistrationSessionRepository
import com.rubp.whattoeat.server.feature.auth.domain.VerificationCodeHmac
import com.rubp.whattoeat.server.feature.invitation.service.InvitationService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.security.crypto.password.PasswordEncoder
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class RegisterServiceTest {
    private val now = Instant.parse("2026-01-01T00:00:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private val accountService = mock(AccountService::class.java)
    private val invitationService = mock(InvitationService::class.java)
    private val emailRateLimitRepository = mock(EmailRateLimitRepository::class.java)
    private val emailCrypto = mock(EmailCrypto::class.java)
    private val verificationCodeHmac = mock(VerificationCodeHmac::class.java)
    private val emailVerificationCodeSender = mock(EmailVerificationCodeSender::class.java)
    private val emailRegistrationSessionRepository = mock(EmailRegistrationSessionRepository::class.java)
    private val passwordEncoder = mock(PasswordEncoder::class.java)
    private val sessionTokenService = mock(SessionTokenService::class.java)
    private val service = createService()

    @Test
    fun init_shouldRejectNonPositiveVerificationTtl() {
        val exception = assertThrows(IllegalArgumentException::class.java) {
            createService(verificationTtl = Duration.ZERO)
        }
        assertEquals("AUTH_REGISTER_VERIFICATION_TTL must be > 0", exception.message)
    }

    @Test
    fun cleanupExpiredSessions_shouldDeleteExpiredSessionsAtCurrentTime() {
        `when`(emailRegistrationSessionRepository.deleteExpired(now)).thenReturn(2)

        service.cleanupExpiredSessions()

        verify(emailRegistrationSessionRepository).deleteExpired(now)
    }

    private fun createService(verificationTtl: Duration = Duration.ofMinutes(10)): RegisterService =
        RegisterService(
            clock = clock,
            accountService = accountService,
            invitationService = invitationService,
            emailRateLimitRepository = emailRateLimitRepository,
            emailCrypto = emailCrypto,
            verificationCodeHmac = verificationCodeHmac,
            emailVerificationCodeSender = emailVerificationCodeSender,
            emailRegistrationSessionRepository = emailRegistrationSessionRepository,
            passwordEncoder = passwordEncoder,
            sessionTokenService = sessionTokenService,
            verificationTtl = verificationTtl
        )
}
