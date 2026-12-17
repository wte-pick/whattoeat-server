package com.rubp.whattoeat.server.feature.auth.model

import com.rubp.whattoeat.server.core.validation.ByteSize
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size


class PasswordLoginRequest(
    email: String,
    @field:NotBlank @field:Size(min = 8, max = 128) val password: String
) {
    @field:NotBlank @field:Email @field:ByteSize(max = 254)
    val email: String = email.trim()
}