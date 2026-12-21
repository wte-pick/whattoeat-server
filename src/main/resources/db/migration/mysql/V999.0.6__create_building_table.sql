CREATE TABLE building (
    id BIGINT NOT NULL AUTO_INCREMENT,
    campus_id BIGINT NOT NULL,
    name VARCHAR(200) NOT NULL,
    normalized_name VARCHAR(200) NOT NULL,
    kind ENUM('CANTEEN', 'OTHER') NOT NULL,
    ordinal INT NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_building_campus_id_normalized_name UNIQUE (campus_id, normalized_name),
    CONSTRAINT fk_building_campus_id FOREIGN KEY (campus_id)
        REFERENCES campus (id) ON DELETE RESTRICT,
    CONSTRAINT ck_building_ordinal CHECK (ordinal >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
