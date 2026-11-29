-- LeagueCode catalog fixtures for the local performance schema.
--
-- Run after Flyway has reached V30. This seeds all product-facing LeagueCode
-- values (plus J_LEAGUE, kept for backward compatibility) with enough linked
-- teams, players and transfers to exercise the list/filter endpoints without
-- calling the external football API.
--
-- Usage:
--   docker compose -f performance/docker-compose.yml exec -T mysql-performance \
--     mysql -uperformance -pperformance_password veyro_performance \
--     < performance/seed/seed-league-code-catalog.sql

INSERT IGNORE INTO team (
    team_name,
    api_football_id,
    league_api_code,
    team_name_ko,
    collection_league_code
)
WITH RECURSIVE
league_catalog AS (
    SELECT 1 AS league_index, 'EPL' AS league_code UNION ALL
    SELECT 2, 'LA_LIGA' UNION ALL
    SELECT 3, 'BUNDESLIGA' UNION ALL
    SELECT 4, 'SERIE_A' UNION ALL
    SELECT 5, 'LIGUE_1' UNION ALL
    SELECT 6, 'K_LEAGUE' UNION ALL
    SELECT 7, 'PRIMEIRA_LIGA' UNION ALL
    SELECT 8, 'EREDIVISIE' UNION ALL
    SELECT 9, 'BELGIAN_PRO_LEAGUE' UNION ALL
    SELECT 10, 'SUPER_LIG' UNION ALL
    SELECT 11, 'AUSTRIAN_BUNDESLIGA' UNION ALL
    SELECT 12, 'SWISS_SUPER_LEAGUE' UNION ALL
    SELECT 13, 'SCOTTISH_PREMIERSHIP' UNION ALL
    SELECT 14, 'GREEK_SUPER_LEAGUE' UNION ALL
    SELECT 15, 'CZECH_LIGA' UNION ALL
    SELECT 16, 'DANISH_SUPERLIGA' UNION ALL
    SELECT 17, 'ELITESERIEN' UNION ALL
    SELECT 18, 'ALLSVENSKAN' UNION ALL
    SELECT 19, 'J_LEAGUE' UNION ALL
    SELECT 20, 'CHAMPIONS_LEAGUE' UNION ALL
    SELECT 21, 'EUROPA_LEAGUE' UNION ALL
    SELECT 22, 'CONFERENCE_LEAGUE' UNION ALL
    SELECT 23, 'FA_CUP' UNION ALL
    SELECT 24, 'EFL_CUP' UNION ALL
    SELECT 25, 'WORLD_CUP'
),
team_numbers AS (
    SELECT 1 AS team_number UNION ALL
    SELECT team_number + 1 FROM team_numbers WHERE team_number < 10
)
SELECT
    CONCAT('VEYRO League ', league_code, ' Team ', LPAD(team_number, 2, '0')),
    994000000 + league_index * 100 + team_number,
    league_code,
    CONCAT('베이로 ', league_code, ' 팀 ', LPAD(team_number, 2, '0')),
    CASE
        WHEN league_code IN (
            'EPL', 'LA_LIGA', 'BUNDESLIGA', 'SERIE_A', 'LIGUE_1', 'K_LEAGUE',
            'PRIMEIRA_LIGA', 'EREDIVISIE', 'BELGIAN_PRO_LEAGUE', 'SUPER_LIG',
            'AUSTRIAN_BUNDESLIGA', 'SWISS_SUPER_LEAGUE', 'SCOTTISH_PREMIERSHIP',
            'GREEK_SUPER_LEAGUE', 'CZECH_LIGA', 'DANISH_SUPERLIGA', 'ELITESERIEN',
            'ALLSVENSKAN', 'J_LEAGUE'
        ) THEN league_code
        ELSE NULL
    END
FROM league_catalog
CROSS JOIN team_numbers;

-- TeamCollectionLeague is intentionally limited to domestic competitions.
-- A team can participate in a cup or continental competition, but that is not
-- its fixed collection league. Keep fixture re-runs corrective as well as
-- idempotent, so an old seed cannot make Hibernate fail while reading teams.
UPDATE team
SET collection_league_code = CASE
    WHEN league_api_code IN (
        'EPL', 'LA_LIGA', 'BUNDESLIGA', 'SERIE_A', 'LIGUE_1', 'K_LEAGUE',
        'PRIMEIRA_LIGA', 'EREDIVISIE', 'BELGIAN_PRO_LEAGUE', 'SUPER_LIG',
        'AUSTRIAN_BUNDESLIGA', 'SWISS_SUPER_LEAGUE', 'SCOTTISH_PREMIERSHIP',
        'GREEK_SUPER_LEAGUE', 'CZECH_LIGA', 'DANISH_SUPERLIGA', 'ELITESERIEN',
        'ALLSVENSKAN', 'J_LEAGUE'
    ) THEN league_api_code
    ELSE NULL
END
WHERE api_football_id BETWEEN 994000101 AND 994002510;

INSERT IGNORE INTO player (
    player_name,
    api_football_id,
    player_name_ko
)
WITH RECURSIVE
league_catalog AS (
    SELECT 1 AS league_index, 'EPL' AS league_code UNION ALL
    SELECT 2, 'LA_LIGA' UNION ALL
    SELECT 3, 'BUNDESLIGA' UNION ALL
    SELECT 4, 'SERIE_A' UNION ALL
    SELECT 5, 'LIGUE_1' UNION ALL
    SELECT 6, 'K_LEAGUE' UNION ALL
    SELECT 7, 'PRIMEIRA_LIGA' UNION ALL
    SELECT 8, 'EREDIVISIE' UNION ALL
    SELECT 9, 'BELGIAN_PRO_LEAGUE' UNION ALL
    SELECT 10, 'SUPER_LIG' UNION ALL
    SELECT 11, 'AUSTRIAN_BUNDESLIGA' UNION ALL
    SELECT 12, 'SWISS_SUPER_LEAGUE' UNION ALL
    SELECT 13, 'SCOTTISH_PREMIERSHIP' UNION ALL
    SELECT 14, 'GREEK_SUPER_LEAGUE' UNION ALL
    SELECT 15, 'CZECH_LIGA' UNION ALL
    SELECT 16, 'DANISH_SUPERLIGA' UNION ALL
    SELECT 17, 'ELITESERIEN' UNION ALL
    SELECT 18, 'ALLSVENSKAN' UNION ALL
    SELECT 19, 'J_LEAGUE' UNION ALL
    SELECT 20, 'CHAMPIONS_LEAGUE' UNION ALL
    SELECT 21, 'EUROPA_LEAGUE' UNION ALL
    SELECT 22, 'CONFERENCE_LEAGUE' UNION ALL
    SELECT 23, 'FA_CUP' UNION ALL
    SELECT 24, 'EFL_CUP' UNION ALL
    SELECT 25, 'WORLD_CUP'
),
team_numbers AS (
    SELECT 1 AS team_number UNION ALL
    SELECT team_number + 1 FROM team_numbers WHERE team_number < 10
),
player_numbers AS (
    SELECT 1 AS player_number UNION ALL
    SELECT player_number + 1 FROM player_numbers WHERE player_number < 25
)
SELECT
    CONCAT('VEYRO ', league_code, ' Player ', LPAD(team_number, 2, '0'), '-', LPAD(player_number, 2, '0')),
    995000000 + league_index * 10000 + team_number * 100 + player_number,
    CONCAT('베이로 ', league_code, ' 선수 ', LPAD(team_number, 2, '0'), '-', LPAD(player_number, 2, '0'))
FROM league_catalog
CROSS JOIN team_numbers
CROSS JOIN player_numbers;

INSERT IGNORE INTO team_player (team_id, player_id)
SELECT team.team_id, player.player_id
FROM team
JOIN player ON player.api_football_id BETWEEN 995000000 AND 995259999
    AND player.player_name LIKE CONCAT('VEYRO ', team.league_api_code, ' Player ',
        LPAD(MOD(team.api_football_id, 100), 2, '0'), '-%')
WHERE team.api_football_id BETWEEN 994000101 AND 994002510;

INSERT IGNORE INTO transfer (
    player_id,
    in_team_id,
    out_team_id,
    transfer_type,
    transfer_date
)
SELECT
    player.player_id,
    in_team.team_id,
    out_team.team_id,
    'PERMANENT',
    DATE_SUB('2026-11-01', INTERVAL MOD(player.api_football_id, 365) DAY)
FROM team AS out_team
JOIN player ON player.api_football_id BETWEEN 995000000 AND 995259999
    AND player.player_name LIKE CONCAT('VEYRO ', out_team.league_api_code, ' Player ',
        LPAD(MOD(out_team.api_football_id, 100), 2, '0'), '-%')
JOIN team AS in_team ON in_team.league_api_code = out_team.league_api_code
    AND in_team.api_football_id = 994000000
        + FLOOR((out_team.api_football_id - 994000000) / 100) * 100
        + MOD(MOD(out_team.api_football_id, 100), 10) + 1
WHERE out_team.api_football_id BETWEEN 994000101 AND 994002510;

-- Every value below must remain valid after a LeagueCode/Flyway change.
SELECT league_api_code, COUNT(*) AS team_count
FROM team
WHERE api_football_id BETWEEN 994000101 AND 994002510
GROUP BY league_api_code
ORDER BY league_api_code;
