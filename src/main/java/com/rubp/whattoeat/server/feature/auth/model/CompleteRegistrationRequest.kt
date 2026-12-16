package com.rubp.whattoeat.server.feature.auth.model

import com.rubp.whattoeat.server.core.validation.ByteSize
import com.rubp.whattoeat.server.core.validation.CleanText
import com.rubp.whattoeat.server.core.validation.DisplaySize
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

class CompleteRegistrationRequest(
    @field:NotBlank @field:ByteSize(min = 22, max = 22) @field:Pattern(regexp = "[A-Za-z0-9_-]+")
    val sessionCode: String,
    username: String,
    @field:NotBlank @field:Size(min = 8, max = 128) val password: String
) {
    @NotBlank @DisplaySize(max = 20) @CleanText
    val username: String = username.trim()
}
