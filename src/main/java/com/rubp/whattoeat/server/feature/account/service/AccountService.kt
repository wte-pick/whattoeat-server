package com.rubp.whattoeat.server.feature.account.service

import com.rubp.whattoeat.server.feature.account.data.AccountEntry
import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.account.exception.EmailAlreadyRegisteredException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant

@Service
class AccountService(
    private val clock: Clock,
    private val accountRepository: AccountRepository,
    private val passwordEncoder: PasswordEncoder
) {

    fun isEmailRegistered(emailHmac: ByteArray): Boolean {
        return accountRepository.existsByEmailHmac(emailHmac)
    }

    @Transactional(propagation = Propagation.MANDATORY)
    fun createActiveAccount(
        username: String,
        rawPassword: String,
        emailCiphertext: ByteArray,
        emailHmac: ByteArray
    ): AccountEntry {
        val account = AccountEntry(
            username,
            passwordEncoder.encode(rawPassword),
            Role.USER,
            AccountStatus.ACTIVE,
            Instant.now(clock)
        )
        account.setEmail(emailCiphertext, emailHmac)

        if (accountRepository.insertIfEmailAbsent(account) == 0) {
            throw EmailAlreadyRegisteredException()
        }
        return accountRepository.findByEmailHmac(emailHmac)
            .orElseThrow { IllegalStateException("Inserted account was not found") }
    }
}
