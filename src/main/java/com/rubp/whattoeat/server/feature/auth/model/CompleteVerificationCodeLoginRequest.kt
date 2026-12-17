package com.rubp.whattoeat.server.feature.auth.model

import com.rubp.whattoeat.server.core.validation.ByteSize
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern

class CompleteVerificationCodeLoginRequest(
    email: String,
    @field:NotBlank @field:Pattern(regexp = "[0-9]{6}") val verificationCode: String
) {
    @field:NotBlank @field:Email @field:ByteSize(max = 254)
    val email: String = email.trim()
}
