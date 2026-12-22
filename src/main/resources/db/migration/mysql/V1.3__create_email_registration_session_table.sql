CREATE TABLE email_registration_session (
    session_code VARBINARY(16) NOT NULL,
    invitation_id BIGINT NOT NULL,
    email_ciphertext VARBINARY(282) NOT NULL,
    email_hmac VARBINARY(32) NOT NULL,
    verification_code_hmac VARBINARY(32) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    verified BIT(1) NOT NULL,

    PRIMARY KEY (session_code),
    INDEX idx_email_registration_session_invitation_id (invitation_id),
    CONSTRAINT fk_email_registration_session_invitation_id FOREIGN KEY (invitation_id)
        REFERENCES invitation (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX idx_email_registration_session_expires_at ON email_registration_session (expires_at);
