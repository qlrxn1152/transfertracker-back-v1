CREATE TABLE core_post (
                           post_id BIGINT NOT NULL AUTO_INCREMENT,
                           journalist_name VARCHAR(50) NOT NULL,
                           content TEXT NOT NULL,
                           external_post_id VARCHAR(255) NOT NULL,
                           external_post_created_at DATETIME(6) NOT NULL,
                           content_created_at DATETIME(6) NOT NULL,
                           is_transfer_related TINYINT(1) NOT NULL,

                           PRIMARY KEY (post_id),

                           CONSTRAINT uk_core_post_external_post_id
                               UNIQUE (external_post_id),

                           INDEX idx_core_post_related (is_transfer_related),
                           INDEX idx_core_post_content_created_at (content_created_at)

) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;