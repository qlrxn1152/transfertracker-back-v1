CREATE TABLE refresh_session (
    session_id VARCHAR(36) NOT NULL,
    member_id BIGINT NOT NULL,
    current_token_hash VARCHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6),
    PRIMARY KEY (session_id),
    UNIQUE KEY uk_refresh_session_token_hash (current_token_hash),
    INDEX idx_refresh_session_member (member_id),
    INDEX idx_refresh_session_expiry (expires_at),
    CONSTRAINT fk_refresh_session_member FOREIGN KEY (member_id)
        REFERENCES member(member_id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE used_refresh_token (
    token_hash VARCHAR(64) NOT NULL,
    session_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (token_hash),
    INDEX idx_used_refresh_token_session (session_id),
    CONSTRAINT fk_used_refresh_token_session FOREIGN KEY (session_id)
        REFERENCES refresh_session(session_id) ON DELETE CASCADE
) ENGINE=InnoDB;
