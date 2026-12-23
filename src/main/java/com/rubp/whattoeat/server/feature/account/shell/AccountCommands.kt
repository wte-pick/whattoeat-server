package com.rubp.whattoeat.server.feature.account.shell

import com.rubp.whattoeat.server.feature.account.model.GrantAdminResult
import com.rubp.whattoeat.server.feature.account.model.RevokeAdminResult
import com.rubp.whattoeat.server.feature.account.service.AccountService
import org.springframework.shell.core.command.annotation.Argument
import org.springframework.shell.core.command.annotation.Command
import org.springframework.stereotype.Component
import javax.security.auth.login.AccountNotFoundException

@Component
class AccountCommands(
    private val accountService: AccountService
) {

    @Command(name = ["admin", "grant"])
    fun grantAdmin(@Argument(index = 0) id: Long): String {
        val result = try {
            accountService.grantAdmin(id)
        } catch (_: AccountNotFoundException) {
            return "Account $id not found. Please check the account ID"
        }

        return when (result) {
            GrantAdminResult.GRANTED -> "Grant admin role to account $id"
            GrantAdminResult.ALREADY_GRANTED -> "Account $id already has admin role"
        }
    }

    @Command(name = ["admin", "revoke"])
    fun revokeAdmin(@Argument(index = 0) id: Long): String {
        val result = try {
            accountService.revokeAdmin(id)
        } catch (_: AccountNotFoundException) {
            return "Account $id not found. Please check the account ID"
        }

        return when (result) {
            RevokeAdminResult.REVOKED -> "Revoke admin role from account $id"
            RevokeAdminResult.ALREADY_REVOKED -> "Account $id does not have admin role"
        }
    }
}