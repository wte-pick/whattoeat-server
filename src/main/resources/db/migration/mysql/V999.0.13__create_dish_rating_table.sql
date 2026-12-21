CREATE TABLE dish_rating (
    id BIGINT NOT NULL AUTO_INCREMENT,
    stall_rating_id BIGINT NOT NULL,
    dish_id BIGINT NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_dish_rating_dish_id_stall_rating_id UNIQUE (dish_id, stall_rating_id),
    INDEX idx_dish_rating_stall_rating_id_dish_id (stall_rating_id, dish_id),
    CONSTRAINT fk_dish_rating_stall_rating_id FOREIGN KEY (stall_rating_id)
        REFERENCES stall_rating (id) ON DELETE CASCADE,
    CONSTRAINT fk_dish_rating_dish_id FOREIGN KEY (dish_id)
        REFERENCES dish (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
