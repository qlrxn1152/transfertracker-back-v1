CREATE TABLE core_post_team (
                                core_post_team_id BIGINT NOT NULL AUTO_INCREMENT,
                                core_post_id BIGINT NOT NULL,
                                team_id BIGINT NOT NULL,

                                PRIMARY KEY (core_post_team_id),

                                CONSTRAINT uk_core_post_team
                                    UNIQUE (core_post_id, team_id),

                                CONSTRAINT fk_core_post_team_post
                                    FOREIGN KEY (core_post_id)
                                        REFERENCES core_post (post_id),

                                CONSTRAINT fk_core_post_team_team
                                    FOREIGN KEY (team_id)
                                        REFERENCES team (team_id),

                                INDEX idx_core_post_team_team_id (team_id)
);

CREATE TABLE core_post_player (
                                  core_post_player_id BIGINT NOT NULL AUTO_INCREMENT,
                                  core_post_id BIGINT NOT NULL,
                                  player_id BIGINT NOT NULL,

                                  PRIMARY KEY (core_post_player_id),

                                  CONSTRAINT uk_core_post_player
                                      UNIQUE (core_post_id, player_id),

                                  CONSTRAINT fk_core_post_player_post
                                      FOREIGN KEY (core_post_id)
                                          REFERENCES core_post (post_id),

                                  CONSTRAINT fk_core_post_player_player
                                      FOREIGN KEY (player_id)
                                          REFERENCES player (player_id),

                                  INDEX idx_core_post_player_player_id (player_id)
);