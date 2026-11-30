CREATE TABLE IF NOT EXISTS weekly_report (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    week_start DATE NOT NULL,
    created_count BIGINT NOT NULL,
    completed_count BIGINT NOT NULL,
    cohort_completed_count BIGINT NOT NULL,
    generated_at DATETIME NOT NULL,
    CONSTRAINT uk_weekly_report_week UNIQUE (week_start)
);
CREATE TABLE IF NOT EXISTS weekly_report_category (
    report_id BIGINT NOT NULL,
    category VARCHAR(255) NOT NULL,
    created_count BIGINT NOT NULL,
    completed_count BIGINT NOT NULL,
    cohort_completed_count BIGINT NOT NULL,
    PRIMARY KEY (report_id, category),
    FOREIGN KEY (report_id) REFERENCES weekly_report(id) ON DELETE CASCADE
);
