package com.rubp.whattoeat.server.feature.account.service

import com.rubp.whattoeat.server.core.data.isUniqueViolation
import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.account.exception.AccountUnavailableException
import com.rubp.whattoeat.server.feature.account.exception.EmailAlreadyRegisteredException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@Service
class AccountService(
    private val accountRepository: AccountRepository
) {
    fun requireActiveRole(accountId: Long): Role {
        return accountRepository.findRoleByIdAndStatus(accountId, AccountStatus.ACTIVE)
            .orElseThrow(::AccountUnavailableException)
    }

    fun requireEmailAvailable(emailHmac: ByteArray) {
        if (accountRepository.existsByEmailHmac(emailHmac)) {
            throw EmailAlreadyRegisteredException()
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    fun createRegisteredAccount(
        username: String,
        passwordHash: String,
        emailCiphertext: ByteArray,
        emailHmac: ByteArray,
        createdAt: Instant
    ): Long {
        val account = AccountEntry(
            username, passwordHash, emailCiphertext, emailHmac, Role.USER, AccountStatus.ACTIVE, createdAt
        )
        return try {
            accountRepository.save(account).id
        } catch (exception: DataIntegrityViolationException) {
            if (exception.isUniqueViolation(AccountEntry.EMAIL_HMAC_UNIQUE_CONSTRAINT)) {
                throw EmailAlreadyRegisteredException()
            }
            throw exception
        }
    }
}
