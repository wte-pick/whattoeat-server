package com.rubp.whattoeat.server.feature.auth.data;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "refresh_token")
public class RefreshTokenEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private long accountId;

    @Column(name = "refresh_token_hash", nullable = false, unique = true)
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
