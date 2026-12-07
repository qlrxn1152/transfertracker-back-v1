ALTER TABLE core_post
    ADD COLUMN classification_status ENUM('PENDING', 'COMPLETED', 'FAILED')
        NOT NULL DEFAULT 'PENDING';

CREATE INDEX idx_core_post_classification_status
    ON core_post (classification_status);