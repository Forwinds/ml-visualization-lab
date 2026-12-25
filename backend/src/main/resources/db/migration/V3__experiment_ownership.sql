CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(32) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
);

ALTER TABLE experiments
    ADD COLUMN user_id BIGINT NULL,
    ADD COLUMN visibility ENUM('PUBLIC', 'PRIVATE') NOT NULL DEFAULT 'PUBLIC',
    ADD CONSTRAINT fk_experiment_user FOREIGN KEY (user_id) REFERENCES users(id),
    ADD INDEX idx_experiment_scope (algorithm, visibility, user_id, id);

ALTER TABLE experiments ALTER COLUMN visibility SET DEFAULT 'PRIVATE';
ALTER TABLE experiments ADD CONSTRAINT chk_experiment_scope CHECK (
    (visibility = 'PUBLIC' AND user_id IS NULL) OR (visibility = 'PRIVATE' AND user_id IS NOT NULL)
);
