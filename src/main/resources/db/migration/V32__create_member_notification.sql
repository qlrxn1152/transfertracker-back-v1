CREATE TABLE member_notification (
    notification_id BIGINT NOT NULL AUTO_INCREMENT,
    member_id BIGINT NOT NULL,
    post_id BIGINT NOT NULL,
    notification_type VARCHAR(20) NOT NULL,
    title VARCHAR(255) NOT NULL,
    message VARCHAR(500) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    read_at DATETIME(6) NULL,
    PRIMARY KEY (notification_id),
    UNIQUE KEY uk_member_notification_post (member_id, post_id),
    INDEX idx_member_notification_list (member_id, notification_id),
    INDEX idx_member_notification_unread (member_id, read_at, notification_id),
    INDEX idx_member_notification_post (post_id),
    CONSTRAINT fk_notification_member FOREIGN KEY (member_id) REFERENCES member(member_id) ON DELETE CASCADE,
    CONSTRAINT fk_notification_post FOREIGN KEY (post_id) REFERENCES post(post_id) ON DELETE CASCADE
) ENGINE=InnoDB;
