CREATE TABLE dish (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(200) NOT NULL,
    normalized_name VARCHAR(200) NOT NULL,
    stall_id BIGINT NOT NULL,
    average_score DOUBLE,
    rating_count BIGINT NOT NULL DEFAULT 0,

    PRIMARY KEY (id),
    CONSTRAINT uk_dish_stall_id_normalized_name UNIQUE (stall_id, normalized_name),
    CONSTRAINT fk_dish_stall_id FOREIGN KEY (stall_id)
        REFERENCES stall (id) ON DELETE CASCADE,
    CONSTRAINT ck_dish_rating_count CHECK (rating_count >= 0),
    CONSTRAINT ck_dish_average_score CHECK (average_score IS NULL OR (average_score >= 0 AND average_score <= 5))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
