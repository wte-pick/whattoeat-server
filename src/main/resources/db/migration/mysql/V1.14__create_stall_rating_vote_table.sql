CREATE TABLE stall_rating_vote (
    id BIGINT NOT NULL AUTO_INCREMENT,
    stall_rating_id BIGINT NOT NULL,
    voter_id BIGINT NOT NULL,
    vote_type ENUM('HELPFUL', 'UNHELPFUL') NOT NULL,
    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_stall_rating_vote_stall_rating_id_voter_id UNIQUE (stall_rating_id, voter_id),
    INDEX idx_stall_rating_vote_voter_id (voter_id),
    CONSTRAINT fk_stall_rating_vote_stall_rating_id FOREIGN KEY (stall_rating_id)
        REFERENCES stall_rating (id) ON DELETE CASCADE,
    CONSTRAINT fk_stall_rating_vote_voter_id FOREIGN KEY (voter_id)
        REFERENCES account (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_bin;
