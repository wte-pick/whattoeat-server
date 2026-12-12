package com.rubp.whattoeat.server.feature.auth.model;

import com.rubp.whattoeat.server.core.validation.ByteSize;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank @Email @ByteSize(max = 254) String email,
        @NotBlank String password
) {
}
