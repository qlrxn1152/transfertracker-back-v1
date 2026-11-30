ALTER TABLE member_notification
    ADD COLUMN reason_details TEXT NULL,
    ADD COLUMN deleted_at DATETIME(6) NULL,
    ADD INDEX idx_notification_visible (member_id, deleted_at, notification_id),
    ADD INDEX idx_notification_visible_unread (member_id, deleted_at, read_at, notification_id);
