# VEYRO 데이터베이스 ERD

main 브랜치 `131c169` 기준, Flyway V1–V33 중 확인한 주요 테이블의 관계를 정리합니다. 가독성을 위해 핵심 컬럼만 표시하며 전체 DDL 및 인덱스의 기준은 [Flyway 마이그레이션](../src/main/resources/db/migration/)입니다. 별도 FK가 없는 리그·시즌 키는 FK로 표시하지 않습니다. 초기 transfer_post 계열의 레거시 테이블은 현재 Post 도메인 중심 설계에서 제외했습니다.

## 1. 선수, 팀 및 이적

```mermaid
erDiagram
    PLAYER ||--o| TEAM_PLAYER : current_membership
    TEAM ||--o{ TEAM_PLAYER : roster
    PLAYER ||--o{ TRANSFER : history
    TEAM ||--o{ TRANSFER : destination
    TEAM ||--o{ TRANSFER : origin
    PLAYER {
        bigint player_id PK
        bigint api_football_id UK
        string player_name
        string player_name_ko
    }
    TEAM {
        bigint team_id PK
        bigint api_football_id UK
        string team_name
        string league_api_code
    }
    TEAM_PLAYER {
        bigint team_player_id PK
        bigint player_id FK,UK
        bigint team_id FK
    }
    TRANSFER {
        bigint transfer_id PK
        bigint player_id FK
        bigint in_team_id FK
        bigint out_team_id FK
        date transfer_date
    }
```

- team_player.player_id UNIQUE: 선수당 현재 소속 팀은 최대 하나입니다. 소속 관계가 없는 선수도 저장할 수 있습니다.
- transfer UNIQUE: (player_id, in_team_id, out_team_id, transfer_date).
- 외부 선수·팀 식별자는 각각 UNIQUE입니다.

## 2. 경기 및 대회

```mermaid
erDiagram
    TEAM ||--o{ FIXTURE : home
    TEAM ||--o{ FIXTURE : away
    FIXTURE ||--o{ FIXTURE_EVENT : timeline
    TEAM ||--o{ FIXTURE_EVENT : event_team
    PLAYER |o--o{ FIXTURE_EVENT : player
    PLAYER |o--o{ FIXTURE_EVENT : related_player
    FIXTURE ||--o{ FIXTURE_LINEUP : lineups
    TEAM ||--o{ FIXTURE_LINEUP : formation
    FIXTURE_LINEUP ||--o{ FIXTURE_LINEUP_PLAYER : participants
    PLAYER ||--o{ FIXTURE_LINEUP_PLAYER : appearance
    TEAM ||--o{ LEAGUE_STANDING : standings
    FIXTURE {
        bigint fixture_id PK
        bigint api_football_id UK
        bigint home_team_id FK
        bigint away_team_id FK
        string league_code
        int season
        datetime kickoff_at
        string status
    }
    FIXTURE_EVENT {
        bigint fixture_event_id PK
        bigint fixture_id FK
        bigint team_id FK
        bigint player_id FK
        bigint related_player_id FK
        int elapsed
        string type
    }
    FIXTURE_LINEUP {
        bigint fixture_lineup_id PK
        bigint fixture_id FK
        bigint team_id FK
        string formation
    }
    FIXTURE_LINEUP_PLAYER {
        bigint fixture_lineup_player_id PK
        bigint fixture_lineup_id FK
        bigint player_id FK
        string fixture_lineup_player_status
    }
    LEAGUE_STANDING {
        bigint league_standing_id PK
        bigint team_id FK
        string league_code
        int season
        string group_name
        int ranking
        int points
    }
    COMPETITION_SEASON {
        bigint competition_season_id PK
        string league_code
        int season
        boolean current_season
        boolean supports_standings
    }
```

- 경기 라인업: (fixture_id, team_id) UNIQUE.
- 라인업 선수: (fixture_lineup_id, player_id) UNIQUE.
- 순위: (league_code, season, group_name, team_id) UNIQUE.
- 대회 시즌: (league_code, season) UNIQUE. Fixture 및 Standing과 리그·시즌 값으로 논리적으로 연결되며 물리 FK는 아닙니다.

## 3. 경기 및 선수 통계

```mermaid
erDiagram
    FIXTURE ||--o{ FIXTURE_STATISTICS : team_stats
    TEAM ||--o{ FIXTURE_STATISTICS : stats
    FIXTURE ||--o{ FIXTURE_PLAYER_STATISTICS : player_stats
    TEAM ||--o{ FIXTURE_PLAYER_STATISTICS : stats
    PLAYER ||--o{ FIXTURE_PLAYER_STATISTICS : stats
    PLAYER ||--o{ PLAYER_SEASON_STATISTICS : season_stats
    TEAM ||--o{ PLAYER_SEASON_STATISTICS : team_stats
    PLAYER ||--o{ PLAYER_RANKING : ranking
    FIXTURE_STATISTICS {
        bigint fixture_statistics_id PK
        bigint fixture_id FK
        bigint team_id FK
        int ball_possession
        decimal expected_goals
    }
    FIXTURE_PLAYER_STATISTICS {
        bigint fixture_player_statistics_id PK
        bigint fixture_id FK
        bigint team_id FK
        bigint player_id FK
        int minutes
        decimal rating
    }
    PLAYER_SEASON_STATISTICS {
        bigint player_season_statistics_id PK
        bigint player_id FK
        bigint team_id FK
        string league_code
        int season
        int goals
        int assists
    }
    PLAYER_RANKING {
        bigint player_ranking_id PK
        bigint player_id FK
        string league_code
        int season
        string ranking_type
        int stat_value
    }
```

통계별 복합 UNIQUE 키는 경기·팀, 경기·팀·선수, 선수·팀·리그·시즌, 선수·리그·시즌·랭킹 유형으로 구성됩니다.

## 4. 게시물 및 처리 상태

```mermaid
erDiagram
    POST ||--o{ POST_TEAM : mapping
    TEAM ||--o{ POST_TEAM : mapping
    POST ||--o{ POST_PLAYER : mapping
    PLAYER ||--o{ POST_PLAYER : mapping
    POST ||--o| POST_SYNC_STATUS : processing
    POST {
        bigint post_id PK
        string external_post_id UK
        string journalist_name
        datetime content_created_at
    }
    POST_TEAM {
        bigint post_team_id PK
        bigint post_id FK
        bigint team_id FK
    }
    POST_PLAYER {
        bigint post_player_id PK
        bigint post_id FK
        bigint player_id FK
    }
    POST_SYNC_STATUS {
        bigint post_sync_status_id PK
        bigint post_id FK,UK
        string current_step
        string current_step_status
        int retry_count
    }
```

외부 게시물 ID와 연결 테이블 복합 UNIQUE 키로 중복을 방지합니다. 게시물당 하나의 처리 상태 레코드에 현재 단계와 상태를 기록합니다.

## 5. 회원, 관심 대상 및 알림·인증

```mermaid
erDiagram
    MEMBER ||--o{ MEMBER_FAVORITE_TEAM : follows
    TEAM ||--o{ MEMBER_FAVORITE_TEAM : followed
    MEMBER ||--o{ MEMBER_FAVORITE_PLAYER : follows
    PLAYER ||--o{ MEMBER_FAVORITE_PLAYER : followed
    MEMBER ||--o{ MEMBER_FAVORITE_SOURCER : follows
    MEMBER ||--o{ MEMBER_FCM_TOKEN : devices
    MEMBER ||--o{ MEMBER_NOTIFICATION : inbox
    POST ||--o{ MEMBER_NOTIFICATION : notification_source
    MEMBER ||--o{ REFRESH_SESSION : sessions
    REFRESH_SESSION ||--o{ USED_REFRESH_TOKEN : consumed
    MEMBER {
        bigint member_id PK
        string login_id UK
        string member_grade
    }
    MEMBER_FAVORITE_TEAM {
        bigint member_favorite_team_id PK
        bigint member_id FK
        bigint team_id FK
    }
    MEMBER_FAVORITE_PLAYER {
        bigint member_favorite_player_id PK
        bigint member_id FK
        bigint player_id FK
    }
    MEMBER_FAVORITE_SOURCER {
        bigint member_favorite_sourcer_id PK
        bigint member_id FK
        string journalist
    }
    MEMBER_FCM_TOKEN {
        bigint member_fcm_token_id PK
        bigint member_id FK
        string token UK
        string platform
    }
    MEMBER_NOTIFICATION {
        bigint notification_id PK
        bigint member_id FK
        bigint post_id FK
        text reason_details
        datetime read_at
        datetime deleted_at
    }
    REFRESH_SESSION {
        string session_id PK
        bigint member_id FK
        string current_token_hash UK
        datetime expires_at
        datetime revoked_at
    }
    USED_REFRESH_TOKEN {
        string token_hash PK
        string session_id FK
    }
```

- 관심 대상은 회원과 대상의 복합 UNIQUE 키로 중복을 방지합니다.
- 알림함은 (member_id, post_id) UNIQUE이며 발생 사유를 reason_details에 보존합니다. deleted_at을 사용해 사용자 삭제를 표현합니다.
- Refresh 세션은 토큰 원문 대신 해시를 저장하고 사용된 해시를 별도 테이블에 보존합니다.

## 유지보수

스키마 변경 시 Flyway 신규 마이그레이션과 해당 영역의 Mermaid ERD를 함께 갱신합니다. 이 문서는 전체 컬럼 목록이나 실행 가능한 DDL을 대체하지 않습니다.
