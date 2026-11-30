# VEYRO 로컬 개발 환경

Java 21, Git, Docker 및 Docker Compose가 필요합니다. 아래는 저장소의 compose.yaml, application.properties 및 .env.example 기준입니다.

## 1. 클론 및 설정

```bash
git clone https://github.com/qlrxn1152/transfertracker-back-v1.git
cd transfertracker-back-v1
cp .env.example .env
```

.env에 MYSQL_ROOT_PASSWORD를 추가하고 MYSQL_USER, MYSQL_PASSWORD, JWT_SECRET, API_FOOTBALL_KEY, X_API_BEARER_TOKEN, OPENAI_API_KEY를 실제 개발 환경에 맞게 설정합니다. JWT_SECRET은 HS256용 32바이트 이상 무작위 키를 Base64로 인코딩합니다. 예시 파일에는 운영 프로필 설정도 있으므로 로컬 실행에는 SPRING_PROFILES_ACTIVE=local로 변경하고 운영 DB 및 운영 자격증명을 사용하지 마세요.

```bash
openssl rand -base64 32
```

실제 키, .env 및 서비스 계정 JSON은 커밋하지 않습니다.

## 2. MySQL 실행

```bash
docker compose up -d mysql
docker compose ps
```

MySQL 8.4는 127.0.0.1:3307에서 접근합니다. application-local.properties는 저장소에 없으므로 src/main/resources/application-local.properties를 로컬에 작성합니다.

```properties
spring.datasource.url=jdbc:mysql://localhost:3307/transfertracker
spring.datasource.username=${MYSQL_USER}
spring.datasource.password=${MYSQL_PASSWORD}
spring.jpa.hibernate.ddl-auto=validate
```

local 프로필에는 경기 동기화 스케줄러와 Kafka 관련 컴포넌트가 존재합니다. 기본 Compose에는 Kafka 브로커가 포함되지 않으므로 Kafka 사용 시 별도 로컬 브로커와 프로필 설정을 확인해야 합니다. 실제 외부 API 호출 비용 및 쿼터에 유의하세요.

## 3. 실행

.env의 필요한 로컬 변수만 IDE 실행 환경 또는 셸에 설정한 뒤 실행합니다.

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

Flyway가 스키마 마이그레이션을 적용합니다. 실제 운영 수집·복구 기능은 로컬에서 활성화하지 마세요. 카카오 OAuth 및 FCM 연동은 별도 자격증명과 설정이 필요합니다. [인증 세션 가이드](auth-refresh-session.md)를 참고하세요.

## 4. 테스트 및 모니터링

```bash
./gradlew test
curl -i http://localhost:8080/actuator/health
```

MySQL Testcontainers 테스트에는 Docker가 필요합니다. Actuator 노출 및 인증 설정에 따라 health 응답이 달라질 수 있습니다.

선택적으로 Grafana 관리자 환경변수를 설정하고 Prometheus, Grafana, Loki, Alloy를 실행할 수 있습니다.

```bash
docker compose up -d prometheus grafana loki alloy
```

Prometheus는 localhost:9090, Grafana는 localhost:3000입니다. 운영 관측 환경과 동일하다고 가정하지 않습니다.

## 5. 성능 테스트 및 종료

[별도 성능 환경 가이드](performance-testing.md)를 사용하세요. 운영 DB에 성능 시드를 적용하지 않습니다.

```bash
docker compose down
```

down -v는 데이터 볼륨을 삭제하므로 주의하세요.
