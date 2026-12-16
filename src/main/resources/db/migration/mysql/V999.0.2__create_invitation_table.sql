CREATE TABLE invitation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARBINARY(16) NOT NULL,
    expires_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_invitation_code UNIQUE (code)
) ENGINE=InnoDB;

CREATE INDEX idx_invitation_expires_at ON invitation (expires_at);
