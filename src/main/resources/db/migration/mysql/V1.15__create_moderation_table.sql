CREATE TABLE moderation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    status ENUM('PENDING', 'APPROVED', 'REJECTED') NOT NULL,
    operation ENUM('CREATE', 'UPDATE') NOT NULL,
    resource_type ENUM('DISH', 'STALL', 'RATING') NOT NULL,
    resource_id BIGINT,
    payload JSON NOT NULL,
    reject_reason VARCHAR(300),
    submitter_id BIGINT NOT NULL,
    moderator_id BIGINT,
    created_at DATETIME(6) NOT NULL,
    moderated_at DATETIME(6),

    PRIMARY KEY (id),
    INDEX idx_moderation_submitter_id_created_at_id (submitter_id, created_at DESC, id DESC),
    INDEX idx_moderation_moderator_id (moderator_id),
    CONSTRAINT fk_moderation_submitter_id FOREIGN KEY (submitter_id)
        REFERENCES account (id) ON DELETE RESTRICT,
    CONSTRAINT fk_moderation_moderator_id FOREIGN KEY (moderator_id)
        REFERENCES account (id) ON DELETE RESTRICT,
    CONSTRAINT ck_moderation_operation_resource_id CHECK (
        (operation = 'UPDATE' AND resource_id IS NOT NULL)
        OR (
            operation = 'CREATE'
            AND (
                (status = 'APPROVED' AND resource_id IS NOT NULL)
                OR (status <> 'APPROVED' AND resource_id IS NULL)
            )
        )
    ),
    CONSTRAINT ck_moderation_status_fields CHECK (
        (
            status = 'PENDING'
            AND moderator_id IS NULL
            AND moderated_at IS NULL
            AND reject_reason IS NULL
        )
        OR (
            status = 'APPROVED'
            AND moderator_id IS NOT NULL
            AND moderated_at IS NOT NULL
            AND reject_reason IS NULL
        )
        OR (
            status = 'REJECTED'
            AND moderator_id IS NOT NULL
            AND moderated_at IS NOT NULL
        )
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX idx_moderation_status_resource_type_created_at_id
    ON moderation (status, resource_type, created_at, id);
