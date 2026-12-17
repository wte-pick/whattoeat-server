package com.rubp.whattoeat.server.feature.auth.model;

import com.rubp.whattoeat.server.core.validation.ByteSize;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordLoginRequest(
        @NotBlank @Email @ByteSize(max = 254) String email,
        @NotBlank @Size(min = 8, max = 128) String password
) {
}
