ALTER TABLE post
    ADD COLUMN transfer_player_id BIGINT NULL,
    ADD COLUMN transfer_from_team_id BIGINT NULL,
    ADD COLUMN transfer_to_team_id BIGINT NULL,
    ADD COLUMN transfer_stage VARCHAR(32) NULL,
    ADD CONSTRAINT fk_post_transfer_player FOREIGN KEY (transfer_player_id) REFERENCES player(player_id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_post_transfer_from FOREIGN KEY (transfer_from_team_id) REFERENCES team(team_id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_post_transfer_to FOREIGN KEY (transfer_to_team_id) REFERENCES team(team_id) ON DELETE SET NULL;
