CREATE TABLE stall_category (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,

    PRIMARY KEY (id),
    CONSTRAINT uk_stall_category_name UNIQUE (name)
) ENGINE=InnoDB;
