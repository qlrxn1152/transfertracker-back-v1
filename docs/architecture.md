# VEYRO 시스템 아키텍처

기준: main 브랜치 `131c169` (2026-11-30). 구현 구조를 요약하며 운영 설정의 활성화 여부와 실제 배포 상태는 별도로 확인해야 합니다.

## 1. 시스템 구성

```mermaid
flowchart TD
    U[Web client] --> W[Vercel frontend]
    W --> API[Spring Boot REST API]
    API --> SEC[Spring Security / JWT]
    SEC --> SVC[Query and command services]
    SVC --> DB[(MySQL 8.4)]
    JOB[Scheduled sync jobs] --> FB[API-Football]
    FB --> JOB
    JOB --> TX[Transactional persistence]
    TX --> DB
    POST[Post ingestion] --> X[X API]
    POST --> AI[OpenAI API]
    POST --> DB
    POST --> K[Kafka - local profile]
    K --> PROC[Post processing]
    POST -->|Direct path| PROC
    REC[Opt-in recovery scheduler] --> PROC
    PROC --> AI
    PROC --> DB
    PROC --> INBOX[Notification inbox]
    INBOX --> DB
    PROC --> FCM[Firebase Cloud Messaging]
    API --> MET[Actuator / Micrometer]
    PROC --> MET
```

- Frontend: Vercel 웹 서비스. Backend: Spring Boot 애플리케이션, Railway 배포 구성.
- 조회 API는 저장된 데이터를 읽으며, 외부 API 동기화는 별도 서비스 및 스케줄러가 수행합니다.
- Kafka consumer는 local 프로필에 한정됩니다. 운영에서 Kafka를 사용한다고 가정하지 않습니다.
- MySQL 스키마는 Flyway로 관리합니다. 로컬 Compose에는 Prometheus, Grafana, Loki, Alloy가 포함되어 있으며 운영 관측 구성과 동일하다는 의미는 아닙니다.

## 2. 도메인별 책임

| 도메인 | 책임 |
| --- | --- |
| player / team / teamplayer / transfer | 선수, 팀, 현재 소속, 이적 이력 |
| fixture | 경기 일정, 결과, 이벤트, 라인업 및 경기 통계 |
| standing / competition | 순위표와 대회 시즌 정보 |
| player statistics | 선수 시즌 통계 및 득점·도움 랭킹 |
| post | 외부 소식 수집, 생성, 분류, 번역, 처리 상태 |
| member / auth | 계정, 관심 대상, JWT와 Refresh 세션 |
| notification | 회원별 알림함과 FCM 토큰 |
| external / monitoring | 외부 API 연동, 운영 스케줄러 및 지표 |

## 3. 트랜잭션 경계

```mermaid
flowchart LR
    C[Controller or scheduler] --> O[Orchestration service]
    O --> E[External API client]
    O --> T[Tx service]
    T --> R[Repository]
    R --> D[(MySQL)]
```

외부 API 호출과 DB 작업을 분리하여 네트워크 대기 시간 동안 DB 트랜잭션이 불필요하게 유지되는 것을 피합니다. 모든 도메인이 동일한 클래스 구조를 사용한다는 의미는 아닙니다.

[ADR-001](decisions/ADR-001-transaction-boundary.md)

## 4. 경기 데이터 동기화

```mermaid
flowchart TD
    A[FixtureScheduler] --> B[Season fixtures - daily]
    A --> C[Live fixtures - 30s delay]
    A --> D[Completion and events - 5m delay]
    A --> E[Upcoming lineups - 5m delay]
    C --> F{Eligible fixtures exist?}
    F -->|Yes| G[API-Football sync]
    F -->|No| H[Skip]
    B --> G
    D --> G
    E --> G
    G --> I[Transactional DB update]
    I --> J[(Fixture and related tables)]
    J --> Q[FixtureQueryService]
```

날짜 조회는 Asia/Seoul 기준 날짜 경계를 Instant로 변환합니다. 경기 통계, 선수 시즌 통계, 순위 및 대회 시즌 정보는 각각의 동기화 서비스를 통해 관리합니다. 스케줄 간격은 코드 설정이며 외부 공급자의 응답이나 운영 갱신 SLA는 아닙니다.

## 5. 게시물 파이프라인과 복구

```mermaid
flowchart TD
    A[X source posts] --> B[Validate and deduplicate]
    B --> C[OpenAI generation]
    C --> D[Save post and processing state]
    D --> E{Local Kafka available?}
    E -->|Yes| F[Post created event]
    E -->|No| G[PostProcessingService]
    F --> G
    G --> H[ASSIGN]
    H --> I[TRANSLATE]
    I --> J[NOTIFICATION]
    J --> L[Persist member inbox]
    L --> M[FCM delivery]
    N[Recovery scheduler - opt-in] --> G
```

단계별 선점과 성공·실패 상태로 재처리 대상을 관리합니다. 실패하거나 결과가 불확실한 알림은 자동 재발송하지 않습니다. 복구 스케줄러는 수집 작업과 공유하는 잠금으로 동시 실행을 제한합니다. 알림함은 별도 REQUIRES_NEW 트랜잭션으로 먼저 저장하며 외부 발송 성공 여부와 분리합니다.

관련 코드: [PostProcessingService](../src/main/java/com/dhoon/transfertracker/internal/post/sync/service/PostProcessingService.java), [NotificationInboxService](../src/main/java/com/dhoon/transfertracker/internal/notification/service/NotificationInboxService.java).

## 6. 인증 세션

```mermaid
sequenceDiagram
    participant B as Browser
    participant A as Auth API
    participant D as MySQL
    B->>A: Login / OAuth callback
    A->>D: Create refresh session
    A-->>B: Access JWT and HttpOnly cookie
    B->>A: Refresh request
    A->>D: Lock session, validate and rotate hash
    A-->>B: New JWT and rotated cookie
    B->>A: Logout
    A->>D: Revoke refresh session
```

Refresh 세션의 절대 만료는 7일이며 회전으로 연장되지 않습니다. 이미 발급된 Access JWT는 만료까지 유효할 수 있습니다. 상세 보안 계약과 레거시 클라이언트 제약은 [인증 문서](auth-refresh-session.md)를 참고하세요.

## 7. 데이터베이스

[도메인별 ERD](erd.md)에서 물리 테이블 관계 및 핵심 제약조건을 확인할 수 있습니다.
