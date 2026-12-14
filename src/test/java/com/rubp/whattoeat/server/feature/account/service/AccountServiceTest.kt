package com.rubp.whattoeat.server.feature.account.service

import com.rubp.whattoeat.server.core.config.PasswordConfig
import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus
import com.rubp.whattoeat.server.feature.account.domain.AuthenticatedAccount
import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.account.exception.AccountUnavailableException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.Mockito.mock
import org.mockito.Mockito.only
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.test.util.ReflectionTestUtils
import java.time.Instant
import java.util.Optional

class AccountServiceTest {
    private val accountRepository = mock(AccountRepository::class.java)
    private val emailCrypto = mock(EmailCrypto::class.java)
    private val passwordEncoder = PasswordConfig().argon2Encoder()
    private val service = AccountService(accountRepository, emailCrypto, passwordEncoder)

    private val accountId = 123L
    private val email = "user@example.com"
    private val emailHmac = ByteArray(32) { it.toByte() }
    private val password = "password"

    @BeforeEach
    fun setUp() {
        `when`(emailCrypto.hmac(email)).thenReturn(emailHmac)
    }

    @ParameterizedTest
    @EnumSource(Role::class)
    fun verifyCredentials_shouldReturnAccountIdAndRoleForActiveAccount(role: Role) {
        givenAccount(role = role)

        val account = service.verifyCredentials(email, password)

        assertEquals(AuthenticatedAccount(accountId, role), account)
        verify(emailCrypto).hmac(email)
        verify(accountRepository, only()).findByEmailHmac(emailHmac)
    }

    @Test
    fun verifyCredentials_shouldRejectUnknownEmail() {
        `when`(accountRepository.findByEmailHmac(emailHmac)).thenReturn(Optional.empty())

        assertThrows(BadCredentialsException::class.java) {
            service.verifyCredentials(email, password)
        }
        verify(accountRepository).findByEmailHmac(emailHmac)
    }

    @ParameterizedTest
    @EnumSource(AccountStatus::class)
    fun verifyCredentials_shouldRejectIncorrectPasswordBeforeCheckingAccountStatus(status: AccountStatus) {
        givenAccount(status = status)

        assertThrows(BadCredentialsException::class.java) {
            service.verifyCredentials(email, "wrong-password")
        }
    }

    @Test
    fun verifyCredentials_shouldRejectDisabledAccountWithCorrectPassword() {
        givenAccount(status = AccountStatus.DISABLED)

        assertThrows(AccountUnavailableException::class.java) {
            service.verifyCredentials(email, password)
        }
    }

    private fun givenAccount(role: Role = Role.USER, status: AccountStatus = AccountStatus.ACTIVE) {
        val account = AccountEntry(
            "user", checkNotNull(passwordEncoder.encode(password)), ByteArray(32), emailHmac,
            role, status, Instant.EPOCH
        )
        ReflectionTestUtils.setField(account, "id", accountId)
        `when`(accountRepository.findByEmailHmac(emailHmac)).thenReturn(Optional.of(account))
    }
}
