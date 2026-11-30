CREATE TABLE entity_mapping_failure (
    failure_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    post_id BIGINT NOT NULL,
    entity_type VARCHAR(16) NOT NULL,
    normalized_name VARCHAR(255) NOT NULL,
    extracted_name VARCHAR(255) NOT NULL,
    reason VARCHAR(32) NOT NULL,
    candidate_count INT NOT NULL,
    attempts INT NOT NULL DEFAULT 1,
    first_seen_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    last_seen_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    resolved_at DATETIME(6) NULL,
    UNIQUE KEY uk_mapping_failure (post_id, entity_type, normalized_name),
    KEY idx_mapping_failure_unresolved (resolved_at, entity_type, reason),
    CONSTRAINT fk_mapping_failure_post FOREIGN KEY (post_id) REFERENCES post(post_id) ON DELETE CASCADE
);
