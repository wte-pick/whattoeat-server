CREATE TABLE email_registration_session (
    session_code BYTEA NOT NULL,
    invitation_id BIGINT NOT NULL,
    email_ciphertext BYTEA NOT NULL,
    email_hmac BYTEA NOT NULL,
    verification_code_hmac BYTEA NOT NULL,
    expires_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    verified BOOLEAN NOT NULL,

    PRIMARY KEY (session_code),
    CONSTRAINT fk_email_registration_session_invitation_id FOREIGN KEY (invitation_id)
        REFERENCES invitation (id) ON DELETE CASCADE
);

CREATE INDEX idx_email_registration_session_expires_at ON email_registration_session (expires_at);
CREATE INDEX idx_email_registration_session_invitation_id ON email_registration_session (invitation_id);
