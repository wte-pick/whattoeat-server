package com.rubp.whattoeat.server.feature.auth.data;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "refresh_token",
        uniqueConstraints = @UniqueConstraint(name = "uk_refresh_token_refresh_token_hash", columnNames = "refresh_token_hash"),
        indexes = {
                @Index(name = "idx_refresh_token_account_id", columnList = "account_id"),
                @Index(name = "idx_refresh_token_expires_at", columnList = "expires_at")
        }
)
public class RefreshTokenEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private long accountId;

    @Column(name = "refresh_token_hash", nullable = false, length = 64)
    private String refreshTokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;


    protected RefreshTokenEntry() { }

    public RefreshTokenEntry(long accountId, String refreshTokenHash, Instant expiresAt) {
        this.accountId = accountId;
        this.refreshTokenHash = refreshTokenHash;
        this.expiresAt = expiresAt;
    }


    public Long getId() {
        return id;
    }

    public long getAccountId() {
        return accountId;
    }

    public String getRefreshTokenHash() {
        return refreshTokenHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
