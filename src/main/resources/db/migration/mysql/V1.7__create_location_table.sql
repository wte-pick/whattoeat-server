CREATE TABLE location (
    id BIGINT NOT NULL AUTO_INCREMENT,
    building_id BIGINT NOT NULL,
    name VARCHAR(200) NOT NULL,
    normalized_name VARCHAR(200) NOT NULL,
    ordinal INT NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_location_building_id_normalized_name UNIQUE (building_id, normalized_name),
    CONSTRAINT fk_location_building_id FOREIGN KEY (building_id)
        REFERENCES building (id) ON DELETE RESTRICT,
    CONSTRAINT ck_location_ordinal CHECK (ordinal >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
