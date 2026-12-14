package com.rubp.whattoeat.server.feature.auth.service

import com.rubp.whattoeat.server.feature.account.service.AccountService
import com.rubp.whattoeat.server.feature.auth.model.LoginRequest
import com.rubp.whattoeat.server.feature.auth.model.LoginResponse
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class LoginService(
    private val accountService: AccountService,
    private val sessionTokenService: SessionTokenService
) {
    @Transactional
    fun login(request: LoginRequest): LoginResponse {
        val account = accountService.verifyCredentials(request.email, request.password)
        val tokens = sessionTokenService.issueTokenPair(account.accountId, account.role)
        return LoginResponse(tokens.accessToken, tokens.refreshToken)
    }
}
