CREATE TABLE IF NOT EXISTS label_colors (
    user_id VARCHAR(191) NOT NULL,
    label_key VARCHAR(40) NOT NULL,
    color CHAR(7) NOT NULL,
    PRIMARY KEY (user_id, label_key)
);