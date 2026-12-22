CREATE TABLE admin_audit_log (
    id BIGINT NOT NULL AUTO_INCREMENT,
    admin_id BIGINT NOT NULL,
    resource_type ENUM(
        'STALL', 'STALL_CATEGORY', 'DISH', 'IMAGE', 'RATING',
        'ACCOUNT', 'INVITATION', 'CAMPUS', 'BUILDING', 'LOCATION'
    ) NOT NULL,
    resource_id BIGINT,
    operation ENUM('CREATE', 'UPDATE', 'DELETE', 'APPROVE', 'REJECT', 'BAN') NOT NULL,
    summary_key VARCHAR(100) NOT NULL,
    summary_args JSON NOT NULL,
    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    INDEX idx_admin_audit_log_admin_id (admin_id),
    CONSTRAINT fk_admin_audit_log_admin_id FOREIGN KEY (admin_id)
        REFERENCES account (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX idx_admin_audit_log_created_at_id
    ON admin_audit_log (created_at DESC, id DESC);
CREATE INDEX idx_admin_audit_log_resource_type_operation_created_at_id
    ON admin_audit_log (resource_type, operation, created_at DESC, id DESC);
