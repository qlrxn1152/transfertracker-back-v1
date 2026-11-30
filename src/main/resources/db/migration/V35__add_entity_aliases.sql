CREATE TABLE player_alias (
    alias_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    player_id BIGINT NOT NULL,
    alias_name VARCHAR(255) NOT NULL,
    normalized_name VARCHAR(255) NOT NULL,
    UNIQUE KEY uk_player_alias (player_id, normalized_name),
    KEY idx_player_alias_name (normalized_name),
    CONSTRAINT fk_player_alias FOREIGN KEY (player_id) REFERENCES player(player_id) ON DELETE CASCADE
);

CREATE TABLE team_alias (
    alias_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    team_id BIGINT NOT NULL,
    alias_name VARCHAR(255) NOT NULL,
    normalized_name VARCHAR(255) NOT NULL,
    UNIQUE KEY uk_team_alias (team_id, normalized_name),
    KEY idx_team_alias_name (normalized_name),
    CONSTRAINT fk_team_alias FOREIGN KEY (team_id) REFERENCES team(team_id) ON DELETE CASCADE
);

INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'PSG', 'psg' FROM team WHERE api_football_id = 85
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Paris Saint-Germain', 'parissaintgermain' FROM team WHERE api_football_id = 85
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, '파리생제르맹', '파리생제르맹' FROM team WHERE api_football_id = 85
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'AC Monza', 'acmonza' FROM team WHERE api_football_id = 1579
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Real Madrid CF', 'realmadridcf' FROM team WHERE api_football_id = 541
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Man City', 'mancity' FROM team WHERE api_football_id = 50
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, '맨시티', '맨시티' FROM team WHERE api_football_id = 50
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Man United', 'manunited' FROM team WHERE api_football_id = 33
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Man Utd', 'manutd' FROM team WHERE api_football_id = 33
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, '맨유', '맨유' FROM team WHERE api_football_id = 33
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Inter Milan', 'intermilan' FROM team WHERE api_football_id = 505
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Internazionale', 'internazionale' FROM team WHERE api_football_id = 505
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Spurs', 'spurs' FROM team WHERE api_football_id = 47
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Arsenal FC', 'arsenalfc' FROM team WHERE api_football_id = 42
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Chelsea FC', 'chelseafc' FROM team WHERE api_football_id = 49
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Liverpool FC', 'liverpoolfc' FROM team WHERE api_football_id = 40
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'FC Barcelona', 'fcbarcelona' FROM team WHERE api_football_id = 529
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Barça', 'barca' FROM team WHERE api_football_id = 529
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Borussia Dortmund', 'borussiadortmund' FROM team WHERE api_football_id = 165
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'BVB', 'bvb' FROM team WHERE api_football_id = 165
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Bayern Munich', 'bayernmunich' FROM team WHERE api_football_id = 157
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'FC Bayern München', 'fcbayernmunchen' FROM team WHERE api_football_id = 157
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO player_alias (player_id, alias_name, normalized_name)
SELECT player_id, 'Jack Grealish', 'jackgrealish' FROM player WHERE api_football_id = 19187
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO player_alias (player_id, alias_name, normalized_name)
SELECT player_id, '잭 그릴리쉬', '잭그릴리쉬' FROM player WHERE api_football_id = 19187
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO player_alias (player_id, alias_name, normalized_name)
SELECT player_id, '잭 그릴리시', '잭그릴리시' FROM player WHERE api_football_id = 19187
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO player_alias (player_id, alias_name, normalized_name)
SELECT player_id, 'Nicolas Jackson', 'nicolasjackson' FROM player WHERE api_football_id = 283058
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO player_alias (player_id, alias_name, normalized_name)
SELECT player_id, '니콜라스 잭슨', '니콜라스잭슨' FROM player WHERE api_football_id = 283058
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO player_alias (player_id, alias_name, normalized_name)
SELECT player_id, 'Bradley Barcola', 'bradleybarcola' FROM player WHERE api_football_id = 161904
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO player_alias (player_id, alias_name, normalized_name)
SELECT player_id, '브래들리 바르콜라', '브래들리바르콜라' FROM player WHERE api_football_id = 161904
ON DUPLICATE KEY UPDATE alias_id = alias_id;
