CREATE TABLE stall_category_link (
    stall_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,

    PRIMARY KEY (stall_id, category_id),
    INDEX idx_stall_category_link_category_id (category_id),
    CONSTRAINT fk_stall_category_link_stall_id FOREIGN KEY (stall_id)
        REFERENCES stall (id) ON DELETE CASCADE,
    CONSTRAINT fk_stall_category_link_category_id FOREIGN KEY (category_id)
        REFERENCES stall_category (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
