package com.rubp.whattoeat.server.feature.auth.controller

import com.rubp.whattoeat.server.feature.auth.model.PasswordLoginRequest
import com.rubp.whattoeat.server.feature.auth.model.LoginResponse
import com.rubp.whattoeat.server.feature.auth.service.LoginService
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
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
}
