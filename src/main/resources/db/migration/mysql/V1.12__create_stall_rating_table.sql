CREATE TABLE stall_rating (
    id BIGINT NOT NULL AUTO_INCREMENT,
    stall_id BIGINT NOT NULL,
    commenter_id BIGINT NOT NULL,
    score DOUBLE NOT NULL,
    comment VARCHAR(1000),
    anonymous BIT(1) NOT NULL DEFAULT b'0',
    created_at DATETIME(6) NOT NULL,
    helpful_count BIGINT NOT NULL DEFAULT 0,
    unhelpful_count BIGINT NOT NULL DEFAULT 0,
    hot_score DOUBLE NOT NULL DEFAULT 0,

    PRIMARY KEY (id),
    INDEX idx_stall_rating_stall_id_created_at_id_commenter_id_score (stall_id, created_at DESC, id DESC, commenter_id, score),
    INDEX idx_stall_rating_commenter_id (commenter_id),
    CONSTRAINT fk_stall_rating_stall_id FOREIGN KEY (stall_id)
        REFERENCES stall (id) ON DELETE CASCADE,
    CONSTRAINT fk_stall_rating_commenter_id FOREIGN KEY (commenter_id)
        REFERENCES account (id) ON DELETE RESTRICT,
    CONSTRAINT ck_stall_rating_score CHECK (score IN (0, 0.5, 1, 1.5, 2, 2.5, 3, 3.5, 4, 4.5, 5)),
    CONSTRAINT ck_stall_rating_helpful_count CHECK (helpful_count >= 0),
    CONSTRAINT ck_stall_rating_unhelpful_count CHECK (unhelpful_count >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;

CREATE INDEX idx_stall_rating_stall_id_hot_score_helpful_count_created_at_id
    ON stall_rating (stall_id, hot_score DESC, helpful_count DESC, created_at DESC, id DESC);
