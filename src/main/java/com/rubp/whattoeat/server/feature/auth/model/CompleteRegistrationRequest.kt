package com.rubp.whattoeat.server.feature.auth.model

import com.rubp.whattoeat.server.core.validation.ByteSize
import com.rubp.whattoeat.server.core.validation.CleanText
import com.rubp.whattoeat.server.core.validation.DisplaySize
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern

class CompleteRegistrationRequest(
    @field:NotBlank @field:ByteSize(min = 22, max = 22) @field:Pattern(regexp = "[A-Za-z0-9_-]+")
    val sessionCode: String,
    username: String,
    @field:NotBlank val password: String
) {
    @NotBlank @DisplaySize(max = 20) @CleanText
    val username: String = username.trim()
}
