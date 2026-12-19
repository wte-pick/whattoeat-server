package com.rubp.whattoeat.server.feature.account.service

import com.rubp.whattoeat.server.core.config.PasswordConfig
import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.account.data.AccountNicknameProjection
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus
import com.rubp.whattoeat.server.feature.account.domain.AuthenticatedAccount
import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.account.exception.AccountUnavailableException
import com.rubp.whattoeat.server.feature.account.exception.EmailAlreadyRegisteredException
import org.hibernate.exception.ConstraintViolationException
import org.hibernate.exception.ConstraintViolationException.ConstraintKind
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyCollection
import org.mockito.Mockito.mock
import org.mockito.Mockito.only
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.test.util.ReflectionTestUtils
import java.sql.SQLException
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
    private val emailCiphertext = ByteArray(48) { 1 }
    private val password = "password"
    private val createdAt = Instant.parse("2026-01-01T00:00:00Z")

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
        `when`(emailCrypto.hmac(email)).thenReturn(emailHmac)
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

    @ParameterizedTest
    @EnumSource(Role::class)
    fun requireActiveRole_shouldReturnRoleForActiveAccount(role: Role) {
        `when`(accountRepository.findRoleByIdAndStatus(accountId, AccountStatus.ACTIVE)).thenReturn(Optional.of(role))

        assertEquals(role, service.requireActiveRole(accountId))
    }

    @Test
    fun requireActiveRole_shouldRejectMissingOrInactiveAccount() {
        `when`(accountRepository.findRoleByIdAndStatus(accountId, AccountStatus.ACTIVE)).thenReturn(Optional.empty())

        assertThrows(AccountUnavailableException::class.java) {
            service.requireActiveRole(accountId)
        }
        verify(accountRepository, only()).findRoleByIdAndStatus(accountId, AccountStatus.ACTIVE)
    }

    @Test
    fun findNicknamesByIds_shouldSkipLookupForEmptyIds() {
        assertTrue(service.findNicknamesByIds(emptyList()).isEmpty())

        verifyNoInteractions(accountRepository)
    }

    @Test
    fun findNicknamesByIds_shouldQueryDistinctIdsOnceAndOmitMissingAccounts() {
        `when`(accountRepository.findNicknamesByIds(anyCollection())).thenReturn(
            listOf(AccountNicknameProjection(9L, "李四"), AccountNicknameProjection(7L, "张三"))
        )

        val nicknames = service.findNicknamesByIds(listOf(7L, 8L, 7L, 9L))

        assertEquals(mapOf(7L to "张三", 9L to "李四"), nicknames)
        val ids = ArgumentCaptor.captor<Collection<Long>>()
        verify(accountRepository, only()).findNicknamesByIds(ids.capture())
        assertEquals(listOf(7L, 8L, 9L), ids.value.sorted())
    }

    @Test
    fun isEmailRegistered_shouldReturnRepositoryResult() {
        `when`(accountRepository.existsByEmailHmac(emailHmac)).thenReturn(true, false)

        assertTrue(service.isEmailRegistered(emailHmac))
        assertFalse(service.isEmailRegistered(emailHmac))
    }

    @ParameterizedTest
    @EnumSource(Role::class)
    fun requireActiveAccountByEmailHmac_shouldReturnAccountForActiveAccount(role: Role) {
        givenAccount(role = role)

        val account = service.requireActiveAccountByEmailHmac(emailHmac)

        assertEquals(AuthenticatedAccount(accountId, role), account)
        verify(accountRepository, only()).findByEmailHmac(emailHmac)
    }

    @Test
    fun requireActiveAccountByEmailHmac_shouldRejectMissingAccount() {
        `when`(accountRepository.findByEmailHmac(emailHmac)).thenReturn(Optional.empty())

        assertThrows(AccountUnavailableException::class.java) {
            service.requireActiveAccountByEmailHmac(emailHmac)
        }
    }

    @Test
    fun requireActiveAccountByEmailHmac_shouldRejectDisabledAccount() {
        givenAccount(status = AccountStatus.DISABLED)

        assertThrows(AccountUnavailableException::class.java) {
            service.requireActiveAccountByEmailHmac(emailHmac)
        }
    }

    @Test
    fun requireEmailAvailable_shouldAcceptUnusedEmail() {
        `when`(accountRepository.existsByEmailHmac(emailHmac)).thenReturn(false)

        service.requireEmailAvailable(emailHmac)

        verify(accountRepository).existsByEmailHmac(emailHmac)
    }

    @Test
    fun requireEmailAvailable_shouldRejectRegisteredEmail() {
        `when`(accountRepository.existsByEmailHmac(emailHmac)).thenReturn(true)

        assertThrows(EmailAlreadyRegisteredException::class.java) {
            service.requireEmailAvailable(emailHmac)
        }
    }

    @Test
    fun createRegisteredAccount_shouldSaveActiveUserAndReturnGeneratedId() {
        `when`(accountRepository.saveAndFlush(any(AccountEntry::class.java))).thenAnswer {
            it.getArgument<AccountEntry>(0).apply { ReflectionTestUtils.setField(this, "id", accountId) }
        }

        val id = service.createRegisteredAccount("user", "password-hash", emailCiphertext, emailHmac, createdAt)

        assertEquals(accountId, id)
        val captor = ArgumentCaptor.forClass(AccountEntry::class.java)
        verify(accountRepository).saveAndFlush(captor.capture())
        val account = captor.value
        assertEquals("user", account.nickname)
        assertEquals("password-hash", account.passwordHash)
        assertArrayEquals(emailCiphertext, account.emailCiphertext)
        assertArrayEquals(emailHmac, account.emailHmac)
        assertEquals(Role.USER, account.role)
        assertEquals(AccountStatus.ACTIVE, account.status)
        assertEquals(createdAt, account.createdAt)
    }

    @Test
    fun createRegisteredAccount_shouldRejectDuplicateEmailOnFlush() {
        `when`(accountRepository.saveAndFlush(any(AccountEntry::class.java)))
            .thenThrow(uniqueViolation(AccountEntry.EMAIL_HMAC_UNIQUE_CONSTRAINT))

        assertThrows(EmailAlreadyRegisteredException::class.java) {
            service.createRegisteredAccount("user", "password-hash", emailCiphertext, emailHmac, createdAt)
        }
    }

    @Test
    fun createRegisteredAccount_shouldRethrowUnrelatedUniqueViolation() {
        val failure = uniqueViolation("other_unique_constraint")
        `when`(accountRepository.saveAndFlush(any(AccountEntry::class.java))).thenThrow(failure)

        val thrown = assertThrows(DataIntegrityViolationException::class.java) {
            service.createRegisteredAccount("user", "password-hash", emailCiphertext, emailHmac, createdAt)
        }
        assertSame(failure, thrown)
    }

    private fun uniqueViolation(constraintName: String): DataIntegrityViolationException {
        val cause = ConstraintViolationException("Duplicate value", SQLException(), ConstraintKind.UNIQUE, constraintName)
        return DataIntegrityViolationException("Account insert failed", cause)
    }

    private fun givenAccount(role: Role = Role.USER, status: AccountStatus = AccountStatus.ACTIVE) {
        val account = AccountEntry(
            "user", checkNotNull(passwordEncoder.encode(password)), ByteArray(32), emailHmac,
            role, status, Instant.EPOCH
        )
        ReflectionTestUtils.setField(account, "id", accountId)
        `when`(emailCrypto.hmac(email)).thenReturn(emailHmac)
        `when`(accountRepository.findByEmailHmac(emailHmac)).thenReturn(Optional.of(account))
    }
}
