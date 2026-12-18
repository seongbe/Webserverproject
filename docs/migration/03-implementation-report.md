# 마이그레이션 구현 기록: JSP → Spring Boot

작성일: 2026-12-18 · 브랜치: `feat/spring-migration` · 기준 문서: [01-before.md](01-before.md), [02-architecture-draft.md](02-architecture-draft.md)

> 범위: 회원, 경기, 좌석, 예매 백엔드 API. 화면(JSP → React)은 화면 담당 작업이라 이 문서에 포함하지 않는다.
> 성능 수치(rps, p99, 커넥션 에러율)는 아직 측정하지 않았다. 같은 스크립트로 측정해 `04-after.md`에 기록한다.

---

## 1. 진행 과정

| 단계 | 내용 | 주요 산출물 |
|---|---|---|
| 0. 기록 | Before 측정(정합성, 성능, 고부하), 전환 설계 확정 | `01-before.md`, `02-architecture-draft.md`, `CLAUDE.md` |
| 1. 기반 | `project/` → `legacy/` 이동, Gradle 프로젝트, 공통 예외 처리, Security, Flyway V1 | `global/`, `V1__init.sql` |
| 2. 회원, 인증 | 가입, 중복확인, 로그인, 로그아웃, 내 정보 | `member/`, `auth/` |
| 3. 경기, 좌석 | 경기 목록·상세, 좌석 현황, 기존 경기 일정 시드 | `match/`, `seat/`, `V2`, `V3` |
| 4. 예매 | 조건부 UPDATE 예매, 멱등성 키, 내 예매, 취소, 만료 기록 정리 스케줄러 | `reservation/` |
| 부가 | Swagger UI(local profile 전용) | `OpenApiConfig` |
| 5. 측정 | Before와 같은 스크립트로 After 측정 | `04-after.md` (예정) |

작업 방식: 단계마다 "바꿀 파일, 이유, 위험한 부분"을 먼저 제안하고 승인받은 범위만 구현했다. 의존성은 승인된 것만 추가했다(security, validation, flyway, lombok, test, springdoc).

### 구조 변화
```mermaid
flowchart LR
    subgraph Before["Before: Model 1"]
        B1[Browser] --> J["JSP 한 파일<br/>HTML + Java + SQL"] -->|요청마다 새 연결| D1[(MySQL<br/>DB 2개)]
    end
    subgraph After["After: 계층 분리"]
        B2[Browser / React] -->|JSON| F[Security 필터<br/>세션, CSRF, 401/403]
        F --> C[Controller<br/>검증, 변환]
        C --> S[Service<br/>로직, 트랜잭션]
        S --> R[Repository<br/>JPA]
        R -->|HikariCP 풀| D2[(MySQL<br/>DB 1개, Flyway)]
    end
```

---

## 2. 구현한 기능 (API 12개)

| 도메인 | 메서드 | 경로 | 인증 | 설명 |
|---|---|---|---|---|
| 회원 | POST | `/api/members` | - | 회원가입 (BCrypt 해시) |
| 회원 | GET | `/api/members/exists?loginId=` | - | 아이디 중복확인 |
| 회원 | GET | `/api/members/me` | 필요 | 내 정보 |
| 인증 | POST | `/api/auth/login` | - | 로그인 (세션 발급, 세션 ID 변경) |
| 인증 | POST | `/api/auth/logout` | 필요 | 로그아웃 (세션 무효화) |
| 경기 | GET | `/api/matches` | - | 경기 목록 + 잔여석 |
| 경기 | GET | `/api/matches/{matchId}` | - | 경기 상세 + 잔여석 |
| 좌석 | GET | `/api/matches/{matchId}/seats` | 필요 | 좌석 현황 (A1~J10 순서) |
| 예매 | POST | `/api/reservations` | 필요 | 예매 (`Idempotency-Key` 필수, 최대 4석) |
| 예매 | GET | `/api/reservations/me` | 필요 | 내 예매 목록 (기존 마이페이지) |
| 예매 | GET | `/api/reservations/{id}` | 필요 | 예매 상세 (기존 구매 상세) |
| 예매 | POST | `/api/reservations/{id}/cancel` | 필요 | 예매 취소 |

- 실패 응답은 모두 `{"code", "message"}` 형식이고, 상황에 맞는 상태 코드(400/401/403/404/405/409/422/503/500)를 쓴다. ErrorCode 17개.
- 시드 데이터: 기존 `ticket_page.jsp`에 하드코딩된 경기 10개(2026년 `CLOSED` 4개, 2027년 `OPEN` 6개) × 100석(A~J열 × 1~10번, 10,000원).
- API 문서: local profile에서 `http://localhost:8080/swagger-ui.html`.

---

## 3. 어려웠던 점과 해결

### 3.1 좌석 중복 판매 (핵심 문제)
- **문제**: 기존 `UPDATE seats SET is_occupied=TRUE WHERE seat_id=?`는 이미 팔린 좌석도 "1행 갱신"으로 처리했다. 동시 요청은 물론 **순서대로 요청해도** 중복 판매됐다(Before: 동시 10명 → 10명 성공).
- **어려운 점**: 흔히 쓰는 "SELECT로 확인 후 UPDATE"(check-then-act)는 두 요청이 동시에 "빈자리"로 판단하는 틈이 있어 해결이 안 된다.
- **해결**: 확인과 변경을 한 문장으로 합친 조건부 UPDATE.
  ```sql
  UPDATE seat SET status='SOLD', reservation_id=?
   WHERE match_id=? AND id IN (...) AND status='AVAILABLE'
  ```
  - InnoDB 행 락: 두 번째 요청은 첫 번째 커밋을 기다린 뒤 최신 값(`SOLD`)을 보고 0행 갱신 → 1명만 성공
  - 갱신 행 수가 요청 좌석 수보다 적으면 `SEAT_ALREADY_RESERVED`(409), 트랜잭션 전체 롤백
  - 좌석 id를 정렬·중복 제거해서 넘겨 데드락 가능성을 줄임
  - 예매 생성, 좌석 점유, 이력, 멱등 기록을 트랜잭션 하나로 묶어 "좌석은 팔렸는데 기록이 없는" 중간 상태를 없앰

### 3.2 같은 키의 동시 요청과 MySQL 스냅샷
- **문제**: 더블 클릭으로 같은 `Idempotency-Key` 요청 두 개가 동시에 오면, 두 번째는 좌석 UPDATE에서 0행으로 실패한다. 이때 "내 다른 요청이 성공한 것"인지 확인해 `IDEMPOTENCY_IN_PROGRESS`로 알려야 한다.
- **어려운 점**: 설계 문서에는 "같은 키 기록이 있으면"이라고만 적혀 있었다. 그런데 MySQL 기본 격리 수준(REPEATABLE READ)에서는 같은 트랜잭션 안에서 다시 조회해도 처음 읽은 시점의 스냅샷만 보여서, 방금 커밋된 기록이 **보이지 않는다.**
- **해결**: 실패한 경우에만 `Propagation.REQUIRES_NEW`(새 트랜잭션)로 기록을 확인한다. 비용은 그 순간 DB 연결 1개를 더 쓰는 것.

### 3.3 Spring Security 6에서 JSON 로그인
- **문제**: 폼 로그인을 쓰지 않고 Controller에서 직접 인증하면, Security가 해 주던 일이 자동으로 일어나지 않는다.
- **해결**:
  - `SecurityContextRepository.saveContext()`로 인증 정보를 세션에 직접 저장
  - `request.changeSessionId()`로 세션 고정 공격 방지
  - 인증이 끝나면 세션에 저장되는 사용자 객체에서 비밀번호 해시 제거(`CredentialsContainer`)
  - CSRF 토큰이 지연 로딩이라 첫 요청에 쿠키가 안 나가 로그인 POST가 막히는 문제 → 매 요청 토큰을 읽는 필터 추가
  - 로그인 전 요청에도 세션이 생기던 문제 → `requestCache` 비활성화

### 3.4 스키마 검증(`ddl-auto=validate`) 통과
- **Hibernate 6 enum**: MySQL에서 enum 필드를 `ENUM` 컬럼으로 기대해 VARCHAR 컬럼과 불일치 → `@JdbcTypeCode(SqlTypes.VARCHAR)`로 고정.
- **`match` 예약어**: MySQL 예약어라 SQL과 `@Table(name = "\`match\`")` 모두 백틱 처리.
- **BaseTimeEntity 규칙**: 설계 ERD에 시각 컬럼이 없던 `reservation_seat`, `idempotency_record`에 컬럼을 추가해 규칙과 스키마를 맞춤.

### 3.5 좌석 번호 정렬
- **문제**: 좌석 번호를 문자열 하나(`seat_no`)로 두면 `A10`이 `A2`보다 앞에 정렬된다.
- **해결**: `seat_row`(A~J) + `seat_number`(1~10)로 분리하고 `ORDER BY seat_row, seat_number`. 이미 로컬 DB에 적용된 V1은 고치지 않고(Flyway 체크섬 불일치 방지) `V2__split_seat_no.sql`로 변경.

### 3.6 도메인 간 순환 참조
- **문제**: 경기 목록에 잔여석을 넣으려면 `MatchService` → `SeatService`가 필요한데, `SeatService`는 이미 `MatchService`를 호출해 순환 참조가 생긴다.
- **해결**: 잔여석 집계만 `MatchServiceImpl`이 `SeatRepository`를 직접 호출하는 예외를 두고, `CLAUDE.md`와 설계 문서에 결정으로 기록. 집계는 `GROUP BY` 한 번으로 처리해 경기 수만큼 쿼리가 나가지 않게 했다.

### 3.7 조회 쿼리 수 (N+1)
- 내 예매 목록은 예매 건수와 관계없이 쿼리 3번(예매 좌석 이력, 좌석, 경기 제목)으로 조립한다. 예매마다 조회하면 건수 × 3번이 된다.

### 3.8 환경 문제
- **MySQL 26.10**: Flyway가 "테스트되지 않은 버전" 경고를 내지만 V1~V3 적용은 정상.
- **Gradle 9.x**: Homebrew 기본 Gradle은 9.x라 Boot 3.5와 맞는 wrapper 8.14.9로 고정.
- **포트 충돌**: Before 측정용 Tomcat이 8080을 쓰고 있어 Spring과 화면 프록시가 엇갈림 → Tomcat 종료 후 Spring을 8080으로 실행.

---

## 4. 개선 결과 (Before → After)

검증 상태: ✅ 실행해서 확인함 · 🟡 코드에 반영, 실행 검증은 QA 예정 · ⏳ 측정 예정

| 지표 (01-before 4장) | Before | After | 상태 |
|---|---|---|---|
| 아이디 중복확인 | HTTP 500 (컴파일 에러) | 200 `{exists}` | ✅ 테스트 |
| 로그아웃 | 세션 유지 | 세션 무효화, 이후 401 | ✅ 테스트 |
| 비밀번호 저장 | 평문 | BCrypt (`$2a$10$...`) | ✅ 테스트 |
| 에러 응답 상태 코드 | 전부 200 + 스택 트레이스 | 400/401/403/404/405/409 등 + `{code, message}` | ✅ 401·403·404·405 확인 |
| DB 구성 | DB 2개 혼용, 생성 SQL 누락 | DB 1개, Flyway V1~V3로 버전 관리 | ✅ 적용 확인 |
| 경기 구분 | 없음 (모든 경기가 100석 공유) | 경기 10개 × 100석, `match_id` FK | ✅ 적용 확인 |
| DB 계정 | 코드에 하드코딩 | `application-local.yml`(커밋 제외) | ✅ |
| 순차 재예매 | 성공 (중복 판매) | 409 `SEAT_ALREADY_RESERVED` | 🟡 |
| 동시 예매 10명, 같은 좌석 | 10명 성공 | 1명 성공 | 🟡 `ReservationConcurrencyTest` |
| 중복 클릭 (같은 키) | 예매 여러 건 | 예매 1건, 같은 응답 | 🟡 |
| 요청당 새 DB 연결 | 1개 | 0개 (HikariCP 풀 최대 10) | ⏳ |
| 동시 200 요청 DB 에러 | 76~79% | 0% 목표 | ⏳ |
| 좌석 조회 rps / p99 (c=20) | 4,265 / 28ms | 같은 스크립트로 측정 | ⏳ |

✅ 테스트: 2단계에서 MockMvc 테스트 17개가 통과했다(MySQL `ticketing_test`). 그 뒤 `SecurityConfig`, `GlobalExceptionHandler`가 바뀌었으므로 QA에서 다시 실행이 필요하다.

### 정리
- **정합성**: 좌석 중복 판매의 원인(검증 없는 UPDATE, 트랜잭션 없음)을 구조적으로 제거했다. 최종 방어선이 DB 조건부 UPDATE라서, 멱등성 처리에 버그가 있어도 좌석이 두 번 팔리지 않는다. 실제 동시성 검증은 QA 결과로 확정한다.
- **보안**: 평문 비밀번호, 하드코딩된 DB 계정, 스택 트레이스 노출, 로그아웃 후 세션 유지, 세션 고정, CSRF 미적용을 모두 해결했다. 단, 기존 DB 비밀번호는 저장소 기록에 남아 있어 변경이 필요하다.
- **구조**: JSP 한 파일에 섞여 있던 화면, 로직, SQL을 Controller / Service / Repository로 분리하고, 서버는 JSON만 반환한다. 화면은 별도(React)로 분리됐다.
- **성능**: 커넥션 풀 도입으로 Before의 `Too many connections`(동시 200에서 76%)가 사라질 것으로 예상하지만, 아직 측정하지 않았다.

---

## 5. 남은 일
1. **QA**: 설계 8장 검증 항목 (동시 예매, 순차 재예매, 멱등성, 취소 후 재판매, 남의 예매 403, 6.6 정합성 쿼리 0건, 회원 테스트 재실행)
2. **After 측정**: `bench_before.sh`의 URL을 바꿔 같은 장비, 같은 조건으로 측정 → `04-after.md`
3. **화면 연동**: 전화번호 `010-1234-5678` 형식, 성별 `MALE`/`FEMALE`, POST마다 `X-XSRF-TOKEN` 헤더
4. **확인 필요**: `@Transactional(timeout = 3)`이 MySQL 락 대기(기본 50초)를 실제로 3초에 끊는지, local이 아닌 profile에서 Swagger가 꺼지는지
5. **보안**: 저장소 기록에 남은 기존 DB 비밀번호 변경
