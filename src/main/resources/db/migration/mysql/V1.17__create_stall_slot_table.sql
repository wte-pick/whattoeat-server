CREATE TABLE stall_slot (
    stall_id BIGINT NOT NULL,
    slot INT NOT NULL,
    location_id BIGINT NOT NULL,
    active BIT(1) NOT NULL,

    PRIMARY KEY (stall_id, slot),
    INDEX idx_stall_slot_stall_id_location_id_active (stall_id, location_id, active),
    CONSTRAINT ck_stall_slot_slot CHECK (slot >= 1),
    CONSTRAINT fk_stall_slot_stall_id_location_id_active FOREIGN KEY (stall_id, location_id, active)
        REFERENCES stall (id, location_id, active) ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE UNIQUE INDEX uk_stall_slot_location_id_active_slot
    ON stall_slot (location_id, (CASE WHEN active = b'1' THEN slot END));
