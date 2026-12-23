package com.rubp.whattoeat.server.feature.account.service

import com.rubp.whattoeat.server.core.data.isUniqueViolation
import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus
import com.rubp.whattoeat.server.feature.account.domain.AuthenticatedAccount
import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.account.exception.AccountNotFoundException
import com.rubp.whattoeat.server.feature.account.exception.AccountUnavailableException
import com.rubp.whattoeat.server.feature.account.exception.EmailAlreadyRegisteredException
import com.rubp.whattoeat.server.feature.account.model.GrantAdminResult
import com.rubp.whattoeat.server.feature.account.model.RevokeAdminResult
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant


@Service
class AccountService(
    private val accountRepository: AccountRepository,
    private val emailCrypto: EmailCrypto,
    private val passwordEncoder: PasswordEncoder
) {
    fun verifyCredentials(email: String, password: String): AuthenticatedAccount {
        val account = accountRepository.findByEmailHmac(emailCrypto.hmac(email))
            .filter { passwordEncoder.matches(password, it.passwordHash) }
            .orElseThrow { BadCredentialsException("Invalid email or password") }

        if (account.status != AccountStatus.ACTIVE) {
            throw AccountUnavailableException()
        }
        return AuthenticatedAccount(account.id, account.role)
    }

    fun isEmailRegistered(emailHmac: ByteArray): Boolean =
        accountRepository.existsByEmailHmac(emailHmac)

    fun requireActiveRole(accountId: Long): Role {
        return accountRepository.findRoleByIdAndStatus(accountId, AccountStatus.ACTIVE)
            .orElseThrow(::AccountUnavailableException)
    }

    fun findNicknamesByIds(ids: Collection<Long>): Map<Long, String> {
        if (ids.isEmpty()) return emptyMap()
        return accountRepository.findNicknamesByIds(ids.toSet())
            .associate { it.id to it.nickname }
    }

    fun requireActiveAccountByEmailHmac(emailHmac: ByteArray): AuthenticatedAccount {
        val entry = accountRepository.findByEmailHmac(emailHmac)
            .filter { it.status == AccountStatus.ACTIVE }
            .orElseThrow(::AccountUnavailableException)
        return AuthenticatedAccount(entry.id, entry.role)
    }

    fun requireEmailAvailable(emailHmac: ByteArray) {
        if (accountRepository.existsByEmailHmac(emailHmac)) {
            throw EmailAlreadyRegisteredException()
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    fun createRegisteredAccount(
        nickname: String,
        passwordHash: String,
        emailCiphertext: ByteArray,
        emailHmac: ByteArray,
        createdAt: Instant
    ): Long {
        val account = AccountEntry(
            nickname, passwordHash, emailCiphertext, emailHmac, Role.USER, AccountStatus.ACTIVE, createdAt
        )
        return try {
            // 雪花 ID 在插入前生成，需在这里触发邮箱唯一约束检查。
            accountRepository.saveAndFlush(account).id
        } catch (exception: DataIntegrityViolationException) {
            if (exception.isUniqueViolation(AccountEntry.EMAIL_HMAC_UNIQUE_CONSTRAINT)) {
                throw EmailAlreadyRegisteredException()
            }
            throw exception
        }
    }

    @Transactional
    fun grantAdmin(id: Long): GrantAdminResult {
        val account = accountRepository.findByIdForUpdate(id).orElseThrow{ AccountNotFoundException() }

        if (account.role == Role.ADMIN) return GrantAdminResult.ALREADY_GRANTED

        account.role = Role.ADMIN
        return GrantAdminResult.GRANTED
    }

    @Transactional
    fun revokeAdmin(id: Long): RevokeAdminResult {
        val account = accountRepository.findByIdForUpdate(id).orElseThrow{ AccountNotFoundException() }

        if (account.role != Role.ADMIN) return RevokeAdminResult.ALREADY_REVOKED

        account.role = Role.USER
        return RevokeAdminResult.REVOKED
    }
}
