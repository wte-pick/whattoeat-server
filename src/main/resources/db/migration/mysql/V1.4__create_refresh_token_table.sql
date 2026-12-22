CREATE TABLE refresh_token (
    id BIGINT NOT NULL AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    refresh_token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_refresh_token_refresh_token_hash UNIQUE (refresh_token_hash),
    INDEX idx_refresh_token_account_id (account_id),
    CONSTRAINT fk_refresh_token_account_id FOREIGN KEY (account_id)
        REFERENCES account (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX idx_refresh_token_expires_at ON refresh_token (expires_at);
