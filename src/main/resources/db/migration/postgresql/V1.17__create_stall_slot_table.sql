CREATE TABLE stall_slot (
    stall_id BIGINT NOT NULL,
    slot INTEGER NOT NULL,
    location_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL,

    PRIMARY KEY (stall_id, slot),
    CONSTRAINT ck_stall_slot_slot CHECK (slot >= 1),
    CONSTRAINT fk_stall_slot_stall_id_location_id_active FOREIGN KEY (stall_id, location_id, active)
        REFERENCES stall (id, location_id, active) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE UNIQUE INDEX uk_stall_slot_location_id_active_slot
    ON stall_slot (location_id, slot)
    WHERE active = TRUE;
