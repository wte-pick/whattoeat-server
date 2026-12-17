package com.rubp.whattoeat.server.feature.auth.service

import com.rubp.whattoeat.server.feature.account.domain.EmailCrypto
import com.rubp.whattoeat.server.feature.account.service.AccountService
import com.rubp.whattoeat.server.feature.auth.data.EmailRateLimitRepository
import com.rubp.whattoeat.server.feature.auth.data.VerificationCodeLoginSessionRepository
import com.rubp.whattoeat.server.feature.auth.domain.EmailVerificationCodeGenerator
import com.rubp.whattoeat.server.feature.auth.domain.VerificationCodeHmac
import com.rubp.whattoeat.server.feature.auth.exception.EmailCooldownException
import com.rubp.whattoeat.server.feature.auth.exception.EmailDailyLimitExceededException
import com.rubp.whattoeat.server.feature.auth.exception.InvalidVerificationCodeException
import com.rubp.whattoeat.server.feature.auth.model.CompleteVerificationCodeLoginRequest
import com.rubp.whattoeat.server.feature.auth.model.PasswordLoginRequest
import com.rubp.whattoeat.server.feature.auth.model.LoginResponse
import com.rubp.whattoeat.server.feature.auth.model.StartVerificationCodeLoginRequest
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration

@Service
class LoginService(
    private val emailRateLimitRepository: EmailRateLimitRepository,
    private val verificationCodeLoginSessionRepository: VerificationCodeLoginSessionRepository,
    private val accountService: AccountService,
    private val sessionTokenService: SessionTokenService,
    private val emailCrypto: EmailCrypto,
    private val verificationCodeHmac: VerificationCodeHmac,
    private val emailVerificationCodeSender: EmailVerificationCodeSender,
    @param:Value($$"${auth.login.verification-ttl}") private val verificationTtl: Duration
) {
    init {
        require(verificationTtl.isPositive) {
            "AUTH_LOGIN_VERIFICATION_TTL must be > 0"
        }
    }

    @Transactional
    fun passwordLogin(request: PasswordLoginRequest): LoginResponse {
        val account = accountService.verifyCredentials(request.email, request.password)
        val tokens = sessionTokenService.issueTokenPair(account.id, account.role)
        return LoginResponse(tokens.accessToken, tokens.refreshToken)
    }

    fun startVerificationCodeLogin(request: StartVerificationCodeLoginRequest) {
        val email = request.email
        val emailHmac = emailCrypto.hmac(request.email)
        val verificationCode = EmailVerificationCodeGenerator.generate().toString()
        val verificationCodeHmac = verificationCodeHmac.computeForLogin(emailHmac, verificationCode)

        if (!emailRateLimitRepository.tryStartCooldown(emailHmac)) {
            throw EmailCooldownException()
        }
        if (!emailRateLimitRepository.tryConsumeDailyLimit(emailHmac)) {
            throw EmailDailyLimitExceededException()
        }

        if (accountService.isEmailRegistered(emailHmac)) {
            if (!emailRateLimitRepository.tryConsumeGlobalDailyLimit()) {
                throw EmailDailyLimitExceededException()
            }
            emailVerificationCodeSender.sendVerificationCode(email, verificationCode, verificationTtl)
            verificationCodeLoginSessionRepository.save(emailHmac, verificationCodeHmac)
        }
    }

    @Transactional
    fun completeVerificationCodeLogin(request: CompleteVerificationCodeLoginRequest): LoginResponse {
        val emailHmac = emailCrypto.hmac(request.email)
        val verificationCodeHmac = verificationCodeHmac.computeForLogin(emailHmac, request.verificationCode)

        if (verificationCodeLoginSessionRepository.deleteIfMatches(emailHmac, verificationCodeHmac)) {
            val account = accountService.requireActiveAccountByEmailHmac(emailHmac)
            val tokenPair = sessionTokenService.issueTokenPair(account.id, account.role)
            return LoginResponse(tokenPair.accessToken, tokenPair.refreshToken)
        } else {
            throw InvalidVerificationCodeException()
        }
    }

}
