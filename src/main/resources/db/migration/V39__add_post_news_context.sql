ALTER TABLE post ADD COLUMN news_type VARCHAR(32) NULL, ADD COLUMN context_analysis_status VARCHAR(24) NULL;
CREATE TABLE post_transfer_context (
 context_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 post_id BIGINT NOT NULL,
 context_order INT NOT NULL,
 player_id BIGINT NULL, from_team_id BIGINT NULL, to_team_id BIGINT NULL,
 player_name VARCHAR(255) NOT NULL, player_name_ko VARCHAR(255) NULL,
 from_team_name VARCHAR(255) NULL, to_team_name VARCHAR(255) NULL,
 transfer_stage VARCHAR(32) NULL, evidence TEXT NOT NULL,
 UNIQUE KEY uk_post_context_order (post_id, context_order),
 CONSTRAINT fk_context_post FOREIGN KEY (post_id) REFERENCES post(post_id) ON DELETE CASCADE,
 CONSTRAINT fk_context_player FOREIGN KEY (player_id) REFERENCES player(player_id) ON DELETE SET NULL,
 CONSTRAINT fk_context_from FOREIGN KEY (from_team_id) REFERENCES team(team_id) ON DELETE SET NULL,
 CONSTRAINT fk_context_to FOREIGN KEY (to_team_id) REFERENCES team(team_id) ON DELETE SET NULL
);
