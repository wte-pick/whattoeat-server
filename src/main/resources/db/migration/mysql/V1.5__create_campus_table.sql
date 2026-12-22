CREATE TABLE campus (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(200) NOT NULL,
    normalized_name VARCHAR(200) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_campus_normalized_name UNIQUE (normalized_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
