CREATE TABLE stall (
    id BIGINT NOT NULL AUTO_INCREMENT,
    slot INT NOT NULL,
    name VARCHAR(200) NOT NULL,
    location_id BIGINT NOT NULL,
    active BIT(1) NOT NULL,
    average_score DOUBLE,
    rating_count BIGINT NOT NULL DEFAULT 0,

    PRIMARY KEY (id),
    INDEX idx_stall_location_id_slot_id (location_id, slot, id),
    CONSTRAINT uk_stall_id_location_id_active UNIQUE (id, location_id, active),
    CONSTRAINT fk_stall_location_id FOREIGN KEY (location_id)
        REFERENCES location (id) ON DELETE RESTRICT,
    CONSTRAINT ck_stall_slot CHECK (slot >= 1),
    CONSTRAINT ck_stall_rating_count CHECK (rating_count >= 0),
    CONSTRAINT ck_stall_average_score CHECK (average_score IS NULL OR (average_score >= 0 AND average_score <= 5))
) ENGINE=InnoDB;

CREATE UNIQUE INDEX uk_stall_location_active_slot
    ON stall (location_id, (CASE WHEN active = b'1' THEN slot END));
