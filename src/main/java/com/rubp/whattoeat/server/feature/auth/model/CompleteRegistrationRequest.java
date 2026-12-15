package com.rubp.whattoeat.server.feature.auth.model;

import com.rubp.whattoeat.server.core.validation.ByteSize;
import com.rubp.whattoeat.server.core.validation.DisplaySize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CompleteRegistrationRequest(
        @NotBlank @ByteSize(min = 22, max = 22) @Pattern(regexp = "[A-Za-z0-9_-]+")
        String sessionCode,
        @NotBlank @DisplaySize(max = 20) @Pattern(regexp = "[^@]*") String username,
        @NotBlank String password
) { }
