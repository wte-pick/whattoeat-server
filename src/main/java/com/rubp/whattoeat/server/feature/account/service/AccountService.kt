package com.rubp.whattoeat.server.feature.account.service

import com.rubp.whattoeat.server.feature.account.data.AccountRepository
import com.rubp.whattoeat.server.feature.account.domain.AccountStatus
import com.rubp.whattoeat.server.feature.account.domain.Role
import com.rubp.whattoeat.server.feature.account.exception.AccountUnavailableException
import org.springframework.stereotype.Service

@Service
class AccountService(
    private val accountRepository: AccountRepository
) {
    fun requireActiveRole(accountId: Long): Role {
        return accountRepository.findRoleByIdAndStatus(accountId, AccountStatus.ACTIVE)
            .orElseThrow(::AccountUnavailableException)
    }
}
