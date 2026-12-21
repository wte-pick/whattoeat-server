CREATE TABLE account (
    id BIGINT NOT NULL AUTO_INCREMENT,
    nickname VARCHAR(100) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    email_ciphertext VARBINARY(282) NOT NULL,
    email_hmac VARBINARY(32) NOT NULL,
    role ENUM('USER', 'ADMIN') NOT NULL,
    status ENUM('ACTIVE', 'DISABLED') NOT NULL,
    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_account_email_hmac UNIQUE (email_hmac)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
