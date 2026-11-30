<div align="center">

# VEYRO

**해외 축구 이적 소식과 선수·팀 정보를 한곳에서 제공하는 축구 정보 서비스**

![Java 21](https://img.shields.io/badge/Java-21-ED8B00)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-6DB33F?logo=springboot&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8.4-4479A1?logo=mysql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=white)

[서비스 바로가기](https://transfertracker-web.vercel.app) · [프론트엔드 저장소](https://github.com/qlrxn1152/transfertracker-front) · [기술 블로그](https://velog.io/@qlrxn115)

</div>

## 프로젝트 소개

VEYRO(기존 TransferTracker)는 여러 외부 데이터 소스에 분산된 축구 정보를 수집하고, 한국어 사용자에게 선수·팀·이적 정보와 해외 축구 소식을 제공하는 서비스입니다.

백엔드 개발에서는 외부 데이터 동기화, 데이터 정합성, 트랜잭션 경계, 조회 성능 및 테스트 자동화에 중점을 두고 있습니다.

## 핵심 기술 경험

| 주제 | 구현 및 검증 |
| --- | --- |
| 대용량 조회 최적화 | 게시물 100만 건 환경에서 실행 계획을 분석하고 인덱스를 개선하여 p95 응답 시간 99.48% 감소 |
| 트랜잭션 설계 | 외부 API 호출과 DB 트랜잭션을 Orchestration Service / Tx Service로 분리 |
| 데이터 정합성 | 외부 식별자와 UNIQUE 제약조건을 활용한 중복 데이터 방지, Flyway 기반 스키마 관리 |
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

| 기능 | 설명 |
| --- | --- |
| 선수·팀 조회 | 선수 기본 정보, 현재 소속 팀 및 팀 상세 정보 조회 |
| 이적 기록 | API-Football 기반 선수 이적 데이터 동기화 및 조회 |
| 해외 축구 소식 | X API 기반 게시물 수집 및 OpenAI API 기반 한국어 번역 |
| 회원 인증 | Spring Security 및 JWT 기반 회원 인증과 관리자 접근 제어 |
| 데이터 관리 | 외부 API 식별자를 활용한 선수·팀 데이터 동기화 |

## 기술 스택

| 분류 | 기술 |
| --- | --- |
| Language / Framework | Java 21, Spring Boot 4.1.1 |
| Web / Security | Spring MVC, RestClient, Spring Security, JWT |
| Persistence | Spring Data JPA, Hibernate, QueryDSL |
| Database / Migration | MySQL 8.4, Flyway |
| Infrastructure | Docker, Docker Compose |
| Testing / Performance | JUnit 5, Mockito, AssertJ, MockMvc, Testcontainers, k6 |
| External APIs | API-Football, X API, OpenAI API |

## 시스템 아키텍처

![VEYRO 시스템 아키텍처](docs/images/standard-diagram.png)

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

![VEYRO ERD](docs/images/erd.png)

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
docker compose up -d
./gradlew bootRun --args='--spring.profiles.active=local'
```

실제 비밀 키와 인증 정보는 저장소에 커밋하지 않습니다.

## 기술 문서

| 문서 | 내용 |
| --- | --- |
| [아키텍처](docs/architecture.md) | 시스템 및 데이터베이스 구조 |
| [도메인 설계](docs/domain-design.md) | 도메인 책임과 비즈니스 규칙 |
| [ADR-001](docs/decisions/ADR-001-transaction-boundary.md) | 외부 API 호출과 DB 트랜잭션 분리 |
| [테스트 설계](docs/testing/testing.md) | 테스트 범위 및 검증 전략 |
| [성능 테스트](docs/performance-testing.md) | 성능 환경 구성, 데이터 시드 및 측정 방법 |
| [로컬 실행](docs/getting-started.md) | 개발 환경 구성 |

