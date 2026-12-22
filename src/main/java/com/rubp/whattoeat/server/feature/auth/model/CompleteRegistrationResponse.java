package com.rubp.whattoeat.server.feature.auth.model;

public record CompleteRegistrationResponse(
        String accessToken,
        String refreshToken
) { }
