<div align="center">

# VEYRO

**해외 축구 뉴스 · 이적 · 경기 일정 · 리그 순위를 한곳에서 제공하는 축구 정보 서비스**

![Java 21](https://img.shields.io/badge/Java-21-ED8B00)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-6DB33F?logo=springboot&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1?logo=mysql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=white)

[서비스 바로가기](https://transfertracker-web.vercel.app) · [프론트엔드 저장소](https://github.com/qlrxn1152/transfertracker-front) · [기술 블로그](https://velog.io/@qlrxn115)

</div>

## 프로젝트 소개

VEYRO(기존 TransferTracker)는 여러 외부 데이터 소스에 분산된 축구 정보를 수집하고, 한국어 사용자에게 선수·팀·이적 정보, 경기 일정과 결과, 리그 순위, 해외 축구 소식 및 개인화 알림을 제공하는 서비스입니다.

백엔드 개발에서는 외부 데이터 동기화, 데이터 정합성, 트랜잭션 경계, 조회 성능 및 테스트 자동화에 중점을 두고 있습니다.

## 핵심 기술 경험

| 주제 | 구현 및 검증 |
| --- | --- |
| 대용량 조회 최적화 | 게시물 100만 건 환경에서 실행 계획을 분석하고 인덱스를 개선하여 p95 응답 시간 99.48% 감소 |
| 트랜잭션 설계 | 외부 API 호출과 DB 트랜잭션을 Orchestration Service / Tx Service로 분리 |
| 데이터 정합성 | 외부 식별자와 UNIQUE 제약조건을 활용한 중복 데이터 방지, Flyway 기반 스키마 관리 |
| 장애 복구 | 게시물 분류·번역·알림 단계별 상태 관리, 실패 격리 및 재처리 |
| 인증 세션 | Refresh Token Rotation, 토큰 해시 저장, 재사용 감지 및 세션 폐기 |
| 알림 정합성 | FCM 발송 전 알림함 독립 커밋, 회원별 중복 방지 및 발생 사유 통합 |
| 테스트 | JUnit 5·Mockito 단위 테스트, MockMvc API 테스트, Testcontainers MySQL 통합 테스트 |
| 성능 검증 환경 | 운영과 분리된 성능 프로필, 시드 데이터 및 k6 기반 반복 측정 |

## 성능 개선 사례: 게시물 100만 건 조회

최신 게시물 30건 조회에서 Full Table Scan 및 Filesort가 발생하는 문제를 확인했습니다. MySQL 실행 계획과 InnoDB Index Extension을 고려하여 `content_created_at` 인덱스를 적용하고 EXPLAIN ANALYZE와 k6로 개선 전후를 비교했습니다.

| 측정 지표 | Before | After |
| --- | ---: | ---: |
| SQL 실행 시간 | 340 ms | 0.583 ms |
| 평균 API 응답 시간 | 8.49 s | 45.33 ms |
| **p95 API 응답 시간** | **10.37 s** | **53.57 ms** |
| 실제 처리량 | 20.41 RPS | 49.98 RPS |
| Dropped Iterations | 1,587 | 0 |

**p95 응답 시간 99.48% 감소** — 기존 로컬 성능 테스트 기록 기준이며 운영 트래픽 측정값은 아닙니다.

[문제 분석 및 개선 과정](https://velog.io/@qlrxn115/VEYRO-성능-개선기-1-게시물-100만건-조회-MySQL-인덱스를-통해-p95-응답-시간-99-단축) · [성능 테스트 재현 가이드](docs/performance-testing.md)

## 주요 기능

| 도메인 | 구현 기능 |
| --- | --- |
| 경기 (Fixture) | 날짜·리그별 경기 일정, 진행 중 경기, 팀별 최근·예정 경기, 경기 결과 및 상세 이벤트·라인업 조회 |
| 리그 순위 (Standing) | 리그·시즌별 순위 조회 및 자동 동기화 |
| 대회 (Competition) | 대회 시즌 정보 관리 및 동기화 |
| 통계 및 랭킹 | 경기별 팀·선수 통계, 선수 시즌 통계, 득점·도움 랭킹 조회 |
| 선수·팀 (Player / Team) | 선수 검색, 팀 상세, 현재 소속 선수단, 한국어 표시 이름 및 외부 데이터 동기화 |
| 이적 (Transfer) | 선수 이적 이력 수집 및 조회 |
| 뉴스 (Post) | X API 게시물 수집, OpenAI 기반 팀·선수 분류 및 한국어 번역 |
| 관심 대상 (Favorite) | 관심 팀·선수·소식 출처 관리 |
| 알림 (Notification) | 관심 대상 기반 FCM 알림, 회원별 알림함, 읽음·미읽음 조회, 읽음 처리 및 삭제 |
| 인증 (Member / Auth) | 회원가입·로그인, 카카오 OAuth, JWT, Refresh Token Rotation 기반 웹 로그인 세션 |

### 경기 및 리그 데이터 동기화

- API-Football의 리그 식별자를 내부 LeagueCode와 연결합니다. 현재 코드에 19개 국내 리그와 6개 컵·국제 대회가 자동 동기화 대상으로 정의되어 있습니다.
- 경기 상태 동기화는 30초 fixed delay로 실행되며, 대상 경기가 없는 경우 외부 호출을 생략합니다.
- 경기 종료·이벤트 및 예정 경기 라인업 동기화는 5분 fixed delay로 실행됩니다.
- 시즌별 경기 일정은 매일 스케줄링하며 날짜별 경기 조회는 한국 시간(Asia/Seoul)의 날짜 경계를 Instant로 변환합니다.
- 경기 상세 조회에서는 라인업 선수들을 일괄 조회하고 라인업 ID로 그룹화합니다.

> 위 내용은 main 브랜치의 구현 및 설정 기준입니다. 모든 대회 데이터의 운영 수집 완료나 실시간 갱신 SLA를 의미하지 않습니다.

## 주요 백엔드 설계 및 문제 해결

### 1. 게시물 처리 실패 격리 및 복구

게시물 수집 이후 팀·선수 분류, 번역, 알림을 단계별로 처리합니다. 중간 단계 실패 시 이미 저장한 게시물을 다시 수집해야 하는 문제를 방지하기 위해 단계별 상태와 재처리 대상을 관리합니다.

```mermaid
flowchart LR
    A[게시물 수집 및 저장] --> B[팀·선수 분류]
    B --> C[한국어 번역]
    C --> D[회원 알림]
    E[복구 스케줄러] -. 실패·지연 단계 재처리 .-> B
    E -.-> C
    E -.-> D
```

- 단계별 선점 및 완료 상태 관리, 게시물 단위 실패 격리
- 배치 크기 20, 재시도 최대 3회, 재시도 지연 5분 및 오래된 처리 상태 복구 기준 30분
- 복구 스케줄러는 명시적 활성화 설정을 사용하며 실패·오래된 알림 발송을 무조건 재시도하지 않음

[구현 코드](src/main/java/com/dhoon/transfertracker/internal/post/sync/service/PostProcessingService.java) · [복구 개선 PR #3](https://github.com/qlrxn1152/transfertracker-back-v1/pull/3)

### 2. Refresh Token Rotation 및 세션 보안

- JWT Access Token과 별도의 7일 절대 만료 Refresh 세션
- Refresh Token 원문 대신 SHA-256 해시 저장, 회전 시 만료 연장 없음
- 비관적 쓰기 잠금으로 토큰 상태 전이 제어, 사용된 토큰 재사용 감지 시 세션 폐기
- HttpOnly 쿠키, 운영 Secure 설정 및 Origin 검증

[인증 설계 및 배포 가이드](docs/auth-refresh-session.md) · [PR #5](https://github.com/qlrxn1152/transfertracker-back-v1/pull/5)

### 3. 회원별 알림함과 FCM 발송 분리

- FCM 외부 호출 전에 REQUIRES_NEW 트랜잭션으로 알림함 저장
- 동일 회원·게시물에 대한 중복 알림 방지 및 관심 팀·선수·출처에 따른 발생 사유 통합
- 커서 기반 알림함 조회, 미읽음 개수, 개별·전체 읽음 처리 및 Soft Delete
- 회원별 데이터 접근 범위와 삭제 격리 검증

[알림함 구현](src/main/java/com/dhoon/transfertracker/internal/notification/service/NotificationInboxService.java) · [PR #6](https://github.com/qlrxn1152/transfertracker-back-v1/pull/6) · [PR #7](https://github.com/qlrxn1152/transfertracker-back-v1/pull/7)

## 기술 스택

| 분류 | 기술 |
| --- | --- |
| Language / Framework | Java 21, Spring Boot 4.1.1 |
| Web / Security | Spring MVC, RestClient, Spring Security, JWT |
| Persistence | Spring Data JPA, Hibernate, QueryDSL |
| Database / Migration | MySQL 8.4, Flyway |
| Infrastructure | Docker, Docker Compose |
| Messaging / Push | Spring Kafka (local 프로필), Firebase Cloud Messaging |
| Monitoring | Spring Boot Actuator, Micrometer, Prometheus, Grafana, Loki, Alloy (로컬 구성) |
| Testing / Performance | JUnit 5, Mockito, AssertJ, MockMvc, Testcontainers, k6 |
| External APIs | API-Football, X API, OpenAI API |

## 시스템 아키텍처

[최신 시스템 아키텍처 및 처리 흐름](docs/architecture.md)

도메인별 패키지를 구성하고 조회(Query), 동기화(Sync), 명령(Command), 번역(Translation) 등의 책임을 분리합니다.

```mermaid
flowchart TD
    A[Controller] --> B[Orchestration Service]
    B --> C[External API Client]
    B --> D[Tx Service]
    D --> E[Repository]
    E --> F[(MySQL)]
```

위 흐름은 외부 API 연동이 필요한 작업의 대표적인 계층 구조입니다. 조회 요청은 외부 API 호출 없이 DB 조회를 수행할 수 있습니다.

| 계층 | 책임 |
| --- | --- |
| Controller | HTTP 요청 처리 및 응답 |
| Orchestration Service | 작업 흐름 조정, 외부 API 연동 |
| Tx Service | DB 작업 및 트랜잭션 경계 |
| Repository | 데이터 조회 및 저장 |
| Domain | 엔티티 상태 및 도메인 규칙 |

외부 네트워크 호출을 DB 트랜잭션 밖에서 처리하는 설계의 배경은 [ADR-001](docs/decisions/ADR-001-transaction-boundary.md)에 기록했습니다.

## 데이터베이스 설계

[최신 도메인별 ERD](docs/erd.md)

- Player와 TeamPlayer를 분리하여 선수 기본 정보와 현재 소속 팀을 관리합니다.
- Transfer는 선수의 이적 이력을 별도로 관리합니다.
- 외부 식별자 및 관계 테이블의 제약조건으로 데이터 정합성을 관리합니다.
- Flyway를 사용해 데이터베이스 스키마 변경 이력을 관리합니다.

## 테스트 및 검증

| 테스트 유형 | 검증 대상 |
| --- | --- |
| 단위 테스트 | 도메인 규칙, 서비스 정상·예외 흐름, 의존성 호출 여부 |
| MVC 테스트 | HTTP 응답, 요청 검증, 인증·인가 정책 |
| DB 통합 테스트 | MySQL 기반 조회 조건, 정렬, 페이지네이션 및 DTO 변환 |
| 부하 테스트 | k6 기반 API 응답 시간, 처리량, 실패율 |

```bash
./gradlew test
```

DB 통합 테스트 실행에는 Docker 환경이 필요합니다. 상세 내용은 [테스트 설계 문서](docs/testing/testing.md)를 참고하세요.

## 로컬 실행

Java 21, Docker 및 Docker Compose가 필요합니다.

```bash
git clone https://github.com/qlrxn1152/transfertracker-back-v1.git
cd transfertracker-back-v1
```

[로컬 개발 환경 가이드](docs/getting-started.md)에 따라 DB 접속 정보, JWT Secret, 외부 API 인증 정보를 설정한 뒤 실행합니다.

```bash
docker compose up -d mysql
./gradlew bootRun --args='--spring.profiles.active=local'
```

실제 비밀 키와 인증 정보는 저장소에 커밋하지 않습니다.

## 기술 문서

| 문서 | 내용 |
| --- | --- |
| [아키텍처](docs/architecture.md) | 시스템 및 데이터베이스 구조 |
| [ERD](docs/erd.md) | 축구 데이터, 경기, 통계, 게시물, 회원·인증·알림 테이블 관계 |
| [도메인 설계](docs/domain-design.md) | 도메인 책임과 비즈니스 규칙 |
| [ADR-001](docs/decisions/ADR-001-transaction-boundary.md) | 외부 API 호출과 DB 트랜잭션 분리 |
| [인증 세션](docs/auth-refresh-session.md) | Refresh Token Rotation 및 배포 계약 |
| [테스트 설계](docs/testing/testing.md) | 테스트 범위 및 검증 전략 |
| [성능 테스트](docs/performance-testing.md) | 성능 환경 구성, 데이터 시드 및 측정 방법 |
| [로컬 실행](docs/getting-started.md) | 개발 환경 구성 |

