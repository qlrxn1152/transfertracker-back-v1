INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Roma', 'roma' FROM team WHERE api_football_id = 497
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'AS Roma', 'asroma' FROM team WHERE api_football_id = 497
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'AS Monaco', 'asmonaco' FROM team WHERE api_football_id = 91
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'RC Strasbourg', 'rcstrasbourg' FROM team WHERE api_football_id = 95
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Swansea City', 'swanseacity' FROM team WHERE api_football_id = 76
ON DUPLICATE KEY UPDATE alias_id = alias_id;
INSERT INTO team_alias (team_id, alias_name, normalized_name)
SELECT team_id, 'Tottenham Hotspur', 'tottenhamhotspur' FROM team WHERE api_football_id = 47
ON DUPLICATE KEY UPDATE alias_id = alias_id;
