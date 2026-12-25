ALTER TABLE experiments
    ADD COLUMN algorithm VARCHAR(32) NOT NULL DEFAULT 'linear-regression',
    RENAME COLUMN mse TO metric_value,
    ADD INDEX idx_experiments_algorithm_id (algorithm, id);
