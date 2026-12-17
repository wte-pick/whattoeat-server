package com.rubp.whattoeat.server.feature.auth.controller

import com.rubp.whattoeat.server.feature.auth.model.CompleteVerificationCodeLoginRequest
import com.rubp.whattoeat.server.feature.auth.model.PasswordLoginRequest
import com.rubp.whattoeat.server.feature.auth.model.LoginResponse
import com.rubp.whattoeat.server.feature.auth.model.StartVerificationCodeLoginRequest
import com.rubp.whattoeat.server.feature.auth.service.LoginService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/auth/login")
class LoginController(
    private val loginService: LoginService
) {
    @PostMapping("/password")
    fun passwordLogin(
        @Valid @RequestBody request: PasswordLoginRequest
    ): LoginResponse = loginService.passwordLogin(request)

    @PostMapping("/start/verification-code")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun startVerificationCodeLogin(
        @Valid @RequestBody request: StartVerificationCodeLoginRequest
    ) = loginService.startVerificationCodeLogin(request)

    @PostMapping("/complete/verification-code")
    fun completeVerificationCodeLogin(
        @Valid @RequestBody request: CompleteVerificationCodeLoginRequest
    ): LoginResponse = loginService.completeVerificationCodeLogin(request)
}
