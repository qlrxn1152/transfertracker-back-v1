ALTER TABLE post
    ADD COLUMN transfer_player_name VARCHAR(255) NULL,
    ADD COLUMN transfer_from_team_name VARCHAR(255) NULL,
    ADD COLUMN transfer_to_team_name VARCHAR(255) NULL;
