package com.rubp.whattoeat.server.feature.auth.service;

import com.rubp.whattoeat.server.feature.account.domain.Role;
import com.rubp.whattoeat.server.feature.account.service.AccountService;
import com.rubp.whattoeat.server.feature.auth.data.RefreshTokenEntry;
import com.rubp.whattoeat.server.feature.auth.data.RefreshTokenRepository;
import com.rubp.whattoeat.server.feature.auth.domain.JwtTokenType;
import com.rubp.whattoeat.server.feature.auth.model.RefreshTokenPairRequest;
import com.rubp.whattoeat.server.feature.auth.model.RefreshTokenPairResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

@Service
public class TokenRefreshService {

    private static final Logger log = LoggerFactory.getLogger(TokenRefreshService.class);

    private final JwtDecoder jwtRefreshDecoder;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AccountService accountService;
    private final Clock clock;

    public TokenRefreshService(
            @Qualifier("jwtRefreshDecoder") JwtDecoder jwtRefreshDecoder,
            JwtTokenService jwtTokenService,
            RefreshTokenRepository refreshTokenRepository,
            AccountService accountService,
            Clock clock
    ) {
        this.jwtRefreshDecoder = jwtRefreshDecoder;
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.accountService = accountService;
        this.clock = clock;
    }


    @Transactional
    public RefreshTokenPairResponse refreshTokenPair(RefreshTokenPairRequest request) {
        String oldRefreshToken = request.refreshToken();
        Jwt oldRefreshJwt = jwtRefreshDecoder.decode(oldRefreshToken);

        String oldHash = jwtTokenService.hashRefreshToken(oldRefreshToken);
        RefreshTokenEntry entry = refreshTokenRepository.findByRefreshTokenHash(oldHash)
                .orElseThrow(() -> new JwtException("Refresh token is invalid or has expired"));

        long accountId = entry.getAccountId();
        if (!Long.toString(accountId).equals(oldRefreshJwt.getSubject())) {
            throw new JwtException("Refresh token subject does not match the stored account ID");
        }
        Role role = accountService.requireActiveRole(accountId);

        Instant expiresAt = Objects.requireNonNull(oldRefreshJwt.getExpiresAt(), "Decoded refresh token must contain the exp claim");
        String newRefreshToken = jwtTokenService.createRefreshToken(accountId, role, expiresAt);
        String accessToken = jwtTokenService.createToken(accountId, role, JwtTokenType.ACCESS);
        String newHash = jwtTokenService.hashRefreshToken(newRefreshToken);

        Instant now = Instant.now(clock);
        if (!expiresAt.isAfter(now) || refreshTokenRepository.replaceRefreshTokenHash(oldHash, newHash, now) != 1) {
            throw new JwtException("Refresh token is invalid or has expired");
        }

        return new RefreshTokenPairResponse(accessToken, newRefreshToken);
    }

    @Scheduled(fixedDelayString = "${jwt.refresh-token-cleanup-interval}")
    @Transactional
    public void cleanupExpiredRefreshTokens() {
        int deletedCount = refreshTokenRepository.deleteExpired(Instant.now(clock));
        if (deletedCount > 0) {
            log.info("Deleted {} expired refresh tokens", deletedCount);
        }
    }
}
