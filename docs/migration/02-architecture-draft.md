# 백엔드 아키텍처: Spring Boot 전환

작성일: 2026-12-18 · 상태: **확정안 v1** · 기준 문서: [01-before.md](01-before.md), [CLAUDE.md](../../CLAUDE.md)

> 범위: 회원, 경기, 좌석, 예매. 게시판, 영상, 캘린더, **결제(PG), 비동기 큐는 범위 밖**입니다(10장 결정 기록 참고).

---

## 0. 기존 문제와 해결 방법

| # | 기존 문제 | 해결 방법 | 위치 |
|---|---|---|---|
| 버그1 | 아이디 중복확인 500 (`===`) | `GET /api/members/exists` → `existsByLoginId()` | member |
| 버그2 | DB 2개(`ProjectDB`, `seongdb`), `user_seats` 생성 SQL 없음 | DB 1개, 데이터소스 1개, 스키마는 Flyway로 버전 관리 | global/config, `db/migration` |
| 버그3 | 로그아웃 시 세션 유지 | Spring Security 로그아웃: 세션 무효화, `JSESSIONID` 삭제 | global/config |
| 버그4 | 좌석 중복 판매 | 조건부 UPDATE, 갱신된 행 수 검사, 단일 트랜잭션 | seat, reservation |
| 버그5 | 경기 구분 없음 | `seat.match_id` FK, `UNIQUE(match_id, seat_row, seat_number)` | match, seat |
| 보안1 | DB 계정 하드코딩 | `application-local.yml`(gitignore)과 환경변수. **기존 비밀번호는 저장소 기록에 남아 있으므로 변경 필요** | 설정 |
| 보안2 | 비밀번호 평문 저장 | `BCryptPasswordEncoder` | member |
| 보안3 | 스택 트레이스 노출 | `GlobalExceptionHandler` → `ErrorResponse(code, message)`, 올바른 상태 코드 | global/exception |
| 보안4 | 저장형 XSS | 서버는 JSON만 반환하고 HTML을 만들지 않음. 입력값은 `@Valid`로 형식 제한(아이디 `^[a-z0-9_]{4,20}$`). 화면은 출력 시 이스케이프 | 전 계층 |
| 구조1~3 | 연결 코드 복사, 연결 누수, 로직과 SQL 혼재 | HikariCP 풀, JPA, Controller/Service/Repository 계층 분리 | 전 계층 |
| 구조4~6 | 헤더 중복, 경로 깨짐, 출력 후 redirect | 서버는 화면을 만들지 않음. 인증 실패는 필터에서 401 JSON으로 응답 | 화면 담당 |

---

## 1. 컴포넌트 구성과 동기/비동기 경계

### 1.1 패키지와 계층
```
com.seongbe.ticketing
├─ member/       MemberController, MemberService(+Impl), MemberRepository, Member, dto/
├─ auth/         AuthController, LoginMember(UserDetails), LoginMemberDetailsService
├─ match/        MatchController, MatchService(+Impl), MatchRepository, Match
├─ seat/         SeatController, SeatService(+Impl), SeatRepository, Seat, SeatStatus
├─ reservation/  ReservationController, ReservationService(+Impl), ReservationRepository,
│                Reservation, ReservationSeat, ReservationStatus,
│                IdempotencyService(+Impl), IdempotencyRecordRepository, IdempotencyRecord
└─ global/
   ├─ common/    BaseTimeEntity
   ├─ exception/ BusinessException, ErrorCode, ErrorResponse, GlobalExceptionHandler
   └─ config/    SecurityConfig, JpaAuditingConfig, SchedulingConfig
```

| 계층 | 규칙 |
|---|---|
| Controller | `@RestController`, RESTful 엔드포인트. `@Valid` 검증과 DTO 변환만 합니다 |
| Service | `XxxService` 인터페이스 + `XxxServiceImpl`. `@Transactional`은 Impl의 public 메서드에 붙이고, 조회 전용은 `readOnly = true` |
| Repository | `JpaRepository<Entity, Long>` 상속. 동시에 상태가 바뀌는 쿼리는 `@Modifying` 조건부 UPDATE로 쓰고 반환된 행 수를 검사합니다 |
| Entity | JPA 어노테이션, `BaseTimeEntity`(createdAt, updatedAt) 상속. setter 대신 의미 있는 메서드(`cancel()`)를 둡니다 |
| DTO | `record`. Entity를 응답으로 직접 반환하지 않습니다 |
| 도메인 간 호출 | 다른 도메인은 **Service 인터페이스**로만 호출합니다. 예: `ReservationServiceImpl` → `SeatService` |

### 1.2 의존 방향
```mermaid
flowchart LR
    MC[MemberController] --> MS[MemberService]
    AC[AuthController] --> AM[AuthenticationManager] --> LDS[LoginMemberDetailsService] --> MS
    MAC[MatchController] --> MAS[MatchService]
    SC[SeatController] --> SS[SeatService]
    RC[ReservationController] --> RS[ReservationService]
    RS --> SS
    RS --> MAS
    RS --> IS[IdempotencyService]
    SS --> MAS
    MAS -.->|잔여석 집계만 예외| SR[SeatRepository]
    MS & MAS & SS & RS & IS --> DB[(MySQL 8<br/>HikariCP)]
    SCH[[Scheduler<br/>만료 멱등 기록 삭제]] --> IS
```
`ReservationService`는 회원 정보를 Service로 조회하지 않습니다. 세션의 `LoginMember.memberId`만 사용합니다.

**예외**: `MatchServiceImpl`은 경기 목록·상세의 잔여석 집계에 한해 `SeatRepository`를 직접 호출합니다. `SeatService`가 이미 `MatchService`를 호출하므로, `SeatService`를 쓰면 서로를 참조하게 되기 때문입니다.

### 1.3 동기/비동기 경계
| 처리 | 방식 | 이유 |
|---|---|---|
| 가입, 로그인, 로그아웃, 조회 | **동기** | 단순 요청과 응답 |
| 예매, 취소 | **동기**, 트랜잭션 1개 | 사용자가 결과(성공 또는 409)를 즉시 알아야 하고, 정합성은 DB가 보장 |
| 만료된 멱등 기록 삭제 | **비동기** (`@Scheduled`, 1시간 간격) | 사용자 요청과 무관하고, 늦게 실행돼도 정합성에 영향 없음 |

원칙: **상태를 바꾸는 처리는 모두 동기 트랜잭션 안에서 끝냅니다.** 메시지 큐는 쓰지 않습니다.

### 1.4 API
| 메서드 | 경로 | 설명 | 인증 | 성공 | 주요 실패 |
|---|---|---|---|---|---|
| POST | `/api/members` | 회원가입 | - | 201 | 400 `INVALID_INPUT`, 409 `DUPLICATE_LOGIN_ID` |
| GET | `/api/members/exists?loginId=` | 아이디 중복확인 | - | 200 `{exists}` | 400 |
| POST | `/api/auth/login` | 로그인(세션 발급) | - | 200 | 401 `INVALID_CREDENTIALS` |
| POST | `/api/auth/logout` | 로그아웃(세션 무효화) | 필요 | 204 | - |
| GET | `/api/members/me` | 내 정보 | 필요 | 200 | 401 `UNAUTHORIZED` |
| GET | `/api/matches` | 경기 목록 | - | 200 | - |
| GET | `/api/matches/{matchId}` | 경기 상세 | - | 200 | 404 `MATCH_NOT_FOUND` |
| GET | `/api/matches/{matchId}/seats` | 좌석 현황 | 필요 | 200 | 404 `MATCH_NOT_FOUND` |
| POST | `/api/reservations` | 예매. 헤더 `Idempotency-Key` 필수 | 필요 | 201 | 400, 404 `SEAT_NOT_FOUND`, 409 `SEAT_ALREADY_RESERVED`, 409 `IDEMPOTENCY_IN_PROGRESS`, 422 `IDEMPOTENCY_KEY_REUSED` |
| GET | `/api/reservations/me` | 내 예매 목록(기존 마이페이지) | 필요 | 200 | 401 |
| GET | `/api/reservations/{id}` | 예매 상세(기존 구매 상세) | 필요 | 200 | 403 `FORBIDDEN`, 404 `RESERVATION_NOT_FOUND` |
| POST | `/api/reservations/{id}/cancel` | 예매 취소 | 필요 | 200 | 403, 409 `INVALID_RESERVATION_STATUS` |

### 1.5 인증: 세션 (Spring Security)
| 항목 | 설계 |
|---|---|
| 로그인 | `AuthController`가 `AuthenticationManager`로 인증하고, `HttpSessionSecurityContextRepository`로 세션에 `SecurityContext`를 저장합니다. Security 6은 자동으로 저장하지 않으므로 직접 저장합니다 |
| 세션 고정 공격 | 로그인 성공 시 세션 ID를 바꿉니다(`changeSessionId`, Security 기본값) |
| 주체 | `LoginMember(memberId, loginId, role)`. 컨트롤러에서 `@AuthenticationPrincipal LoginMember`로 받습니다 |
| 로그아웃 | `logoutUrl("/api/auth/logout")`, `invalidateHttpSession(true)`, `deleteCookies("JSESSIONID")`. 성공하면 204를 반환합니다(redirect하지 않음) |
| 미인증 요청 | `AuthenticationEntryPoint`에서 401 `ErrorResponse`를 반환합니다. 로그인 페이지로 redirect하지 않습니다 |
| 쿠키 | `HttpOnly`, `SameSite=Lax`, 운영에서는 `Secure` |
| CSRF | 켭니다. `CookieCsrfTokenRepository.withHttpOnlyFalse()`를 쓰고, 화면은 상태를 바꾸는 요청마다 `X-XSRF-TOKEN` 헤더를 보냅니다(화면 담당과 합의 필요) |
| 비밀번호 | `BCryptPasswordEncoder`(strength 10). 로그에 출력하지 않습니다 |

---

## 2. DB 스키마

### 2.1 ERD
```mermaid
erDiagram
    member ||--o{ reservation : "member_id FK"
    match  ||--o{ seat        : "match_id FK"
    match  ||--o{ reservation : "match_id FK"
    reservation ||--|{ reservation_seat : "reservation_id FK"
    seat ||--o{ reservation_seat : "seat_id FK"
    member ||--o{ idempotency_record : "member_id FK"

    member { bigint id PK
             varchar login_id UK
             varchar password_hash "BCrypt"
             varchar name
             varchar phone
             varchar gender
             varchar role "USER/ADMIN"
             datetime created_at
             datetime updated_at }
    match { bigint id PK
            varchar title
            varchar venue
            datetime starts_at
            varchar status "SCHEDULED/OPEN/CLOSED"
            datetime created_at
            datetime updated_at }
    seat { bigint id PK
           bigint match_id FK
           varchar seat_row "A~J, UK(match_id, seat_row, seat_number)"
           int seat_number "1~10"
           int price
           varchar status "AVAILABLE/SOLD"
           bigint reservation_id "현재 점유한 예매, nullable"
           datetime created_at
           datetime updated_at }
    reservation { bigint id PK
                  bigint member_id FK
                  bigint match_id FK
                  varchar status "CONFIRMED/CANCELLED"
                  int total_amount
                  datetime cancelled_at
                  datetime created_at
                  datetime updated_at }
    reservation_seat { bigint id PK
                       bigint reservation_id FK
                       bigint seat_id FK
                       int price "예매 시점 가격" }
    idempotency_record { bigint id PK
                         bigint member_id FK
                         varchar idem_key "UK(member_id, idem_key)"
                         char request_hash "SHA-256"
                         bigint reservation_id
                         datetime expires_at
                         datetime created_at }
```

### 2.2 설계 판단
- **좌석 상태의 기준은 `seat` 행 하나입니다.** `seat.status`와 `seat.reservation_id`로 누가 점유했는지 표현합니다. `reservation_seat`는 이력이라서 좌석 하나에 여러 행이 생길 수 있습니다(취소 후 재판매).
- **좌석 상태는 enum `AVAILABLE`/`SOLD`입니다.** 결제를 넣지 않기로 해서 임시 점유(HELD)는 쓰지 않습니다. 나중에 필요하면 enum 값과 컬럼만 추가하면 됩니다.
- 예매는 생성되면 바로 `CONFIRMED`입니다. 취소하면 `CANCELLED`가 되고 좌석은 `AVAILABLE`로 돌아갑니다.
- 경기를 만들 때 좌석을 함께 생성합니다. 초기 데이터(경기 몇 개와 경기당 100석)는 Flyway 시드로 넣습니다. 기존 `ticket_page.jsp`에 하드코딩된 경기 일정을 옮깁니다(`V3__seed_matches_and_seats.sql`, 경기 10개 × 100석, 전 좌석 10,000원).
- **좌석 번호는 열 `seat_row`(A~J)와 번호 `seat_number`(1~10)로 나눠 저장합니다.** `ORDER BY seat_row, seat_number`로 정렬하면 번호가 숫자로 정렬됩니다(A2가 A10보다 앞). 문자열 하나(`seat_no`)로 두면 `A10`이 `A2`보다 앞에 옵니다. V1의 `seat_no`는 `V2__split_seat_no.sql`에서 나눴습니다.
- `reservation_seat.price`에 예매 시점의 가격을 저장해서 좌석 가격이 바뀌어도 기록이 유지되게 합니다. 금액은 `int`(원 단위)로 저장합니다.
- 모든 FK에 제약을 겁니다. 행을 삭제하지 않고 상태 값으로 처리합니다. 예외는 만료된 `idempotency_record`뿐입니다.
- 스키마는 Flyway(`src/main/resources/db/migration/V1__init.sql`)로 관리하고 `ddl-auto`는 `validate`로 둡니다.
- 문자셋은 `utf8mb4`입니다. 기존 `logout.jsp`의 EUC-KR 같은 인코딩 혼재를 없앱니다.

### 2.3 인덱스
| 테이블 | 인덱스 | 용도 |
|---|---|---|
| member | `UK(login_id)` | 로그인, 중복확인, 동시 가입 시 중복 방지(최종 방어선) |
| seat | `UK(match_id, seat_row, seat_number)` | 경기별 좌석 번호 중복 방지 |
| seat | `IDX(match_id, status)` | 좌석 현황 조회, 잔여석 수 |
| reservation | `IDX(member_id, created_at)` | 내 예매 목록 |
| reservation_seat | `IDX(reservation_id)`, `IDX(seat_id)` | 조인 |
| idempotency_record | `UK(member_id, idem_key)`, `IDX(expires_at)` | 멱등성 확인, 만료 레코드 삭제 |

---

## 3. 락 전략

### 3.1 선택안: 원자적 조건부 UPDATE
```sql
-- 예매
UPDATE seat
   SET status = 'SOLD', reservation_id = :reservationId, updated_at = NOW()
 WHERE match_id = :matchId
   AND id IN (:seatIds)
   AND status = 'AVAILABLE';
-- 갱신된 행 수 < seatIds.size()  →  SEAT_ALREADY_RESERVED, 트랜잭션 전체 롤백

-- 취소 (본인 예매로 점유한 좌석만 해제)
UPDATE seat
   SET status = 'AVAILABLE', reservation_id = NULL, updated_at = NOW()
 WHERE reservation_id = :reservationId AND status = 'SOLD';

UPDATE reservation
   SET status = 'CANCELLED', cancelled_at = NOW()
 WHERE id = :reservationId AND member_id = :memberId AND status = 'CONFIRMED';
-- 0행이면 INVALID_RESERVATION_STATUS (이미 취소됨, 동시 취소 방지)
```
- InnoDB는 UPDATE할 때 **최신 커밋 값을 읽고(current read)** 해당 행에 배타 락을 겁니다. 동시에 들어온 두 번째 요청은 첫 번째 요청이 커밋할 때까지 기다린 뒤 `status`가 이미 `SOLD`인 것을 보고 0행을 갱신합니다. 따라서 **1명만 성공**합니다.
- 먼저 SELECT하고 나중에 UPDATE하는 방식(check-then-act)은 쓰지 않습니다. 기존 버그4가 이 구조에서 나왔습니다.
- **여러 좌석은 UPDATE 한 문장으로** 처리하고, 서비스에서 `seatIds`를 오름차순 정렬하고 중복을 제거해서 넘깁니다. 락을 서로 반대 순서로 잡아 생기는 데드락을 줄입니다.
- 요청한 좌석 ID가 존재하지 않거나 다른 경기의 좌석이면 `SEAT_NOT_FOUND`로 구분합니다. 조건부 UPDATE 결과가 부족할 때만 존재 여부를 한 번 더 조회합니다.
- 한 번에 예매할 수 있는 좌석 수를 제한합니다(예: 최대 4석, `@Size(max = 4)`).
- 격리 수준은 MySQL 기본값인 `REPEATABLE READ`를 씁니다.
- JPA 주의점: `@Modifying(clearAutomatically = true, flushAutomatically = true)`로 영속성 컨텍스트에 남은 옛 값을 비웁니다.
- 락 대기 상한은 `@Transactional(timeout = 3)`으로 둡니다. 시간이 초과되면 503으로 응답하고 클라이언트가 재시도할 수 있게 합니다.

### 3.2 예매 시퀀스
```mermaid
sequenceDiagram
    actor U as 사용자
    participant C as ReservationController
    participant S as ReservationServiceImpl
    participant IS as IdempotencyService
    participant SS as SeatService
    participant DB as MySQL
    U->>C: POST /api/reservations<br/>Idempotency-Key, {matchId, seatIds}
    C->>S: reserve(memberId, key, request)
    S->>IS: findCompleted(memberId, key, hash)
    alt 이미 완료된 같은 요청
        IS-->>S: reservationId
        S-->>U: 201 (저장된 예매 반환, 새로 만들지 않음)
    else 처음 요청
        S->>DB: INSERT reservation (CONFIRMED)
        S->>SS: sell(matchId, sortedSeatIds, reservationId)
        SS->>DB: UPDATE seat ... AND status='AVAILABLE'
        alt 갱신 행 수 == 요청 좌석 수
            S->>DB: INSERT reservation_seat × n
            S->>IS: save(memberId, key, hash, reservationId)
            IS->>DB: INSERT idempotency_record (UK 충돌 시 4장)
            S-->>U: 201
        else 부족
            SS-->>S: throw BusinessException(SEAT_ALREADY_RESERVED)
            Note over S,DB: 전체 롤백 (예매, 좌석, 멱등 기록)
            S-->>U: 409 {code, message}
        end
    end
```

### 3.3 코드 뼈대
```java
// global/common
@Getter @MappedSuperclass @EntityListeners(AuditingEntityListener.class)
public abstract class BaseTimeEntity {
    @CreatedDate @Column(nullable = false, updatable = false) private LocalDateTime createdAt;
    @LastModifiedDate @Column(nullable = false) private LocalDateTime updatedAt;
}

// seat
@Entity @Table(name = "seat",
    uniqueConstraints = @UniqueConstraint(name = "uk_seat_match_row_number", columnNames = {"match_id", "seat_row", "seat_number"}),
    indexes = @Index(name = "idx_seat_match_status", columnList = "match_id, status"))
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Seat extends BaseTimeEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "match_id", nullable = false) private Match match;
    @Column(name = "seat_row", nullable = false, length = 2) private String seatRow;
    @Column(name = "seat_number", nullable = false) private int seatNumber;
    @Column(nullable = false) private int price;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private SeatStatus status;
    private Long reservationId;
}

public interface SeatRepository extends JpaRepository<Seat, Long> {
    List<Seat> findByMatchIdOrderBySeatRowAscSeatNumberAsc(Long matchId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE Seat s SET s.status = SeatStatus.SOLD, s.reservationId = :reservationId
         WHERE s.match.id = :matchId AND s.id IN :seatIds AND s.status = SeatStatus.AVAILABLE
        """)
    int sellIfAvailable(@Param("matchId") Long matchId, @Param("seatIds") List<Long> seatIds,
                        @Param("reservationId") Long reservationId);
}

// reservation
public interface ReservationService {
    ReservationResponse reserve(Long memberId, String idempotencyKey, ReservationRequest request);
    List<ReservationResponse> findMyReservations(Long memberId);
    ReservationResponse findMyReservation(Long memberId, Long reservationId);
    ReservationResponse cancel(Long memberId, Long reservationId);
}

@Service @RequiredArgsConstructor
public class ReservationServiceImpl implements ReservationService {
    private final ReservationRepository reservationRepository;
    private final SeatService seatService;            // 다른 도메인은 Service로만 호출
    private final MatchService matchService;
    private final IdempotencyService idempotencyService;

    @Override @Transactional(timeout = 3)
    public ReservationResponse reserve(Long memberId, String key, ReservationRequest req) {
        // 1) 멱등성 확인 → 2) 경기 예매 가능 여부 → 3) 예매 생성
        // 4) seatService.sell() 조건부 UPDATE → 5) 이력 저장 → 6) 멱등 기록 저장
    }
}

// global/exception
public record ErrorResponse(String code, String message) {}
```
> `@Transactional`은 Impl의 public 메서드에 붙여야 프록시가 적용됩니다. 같은 클래스 안에서 호출하면 트랜잭션이 적용되지 않습니다.

### 3.4 ErrorCode
| 코드 | HTTP | 상황 |
|---|---|---|
| `INVALID_INPUT` | 400 | `@Valid` 실패, `Idempotency-Key` 누락 |
| `INVALID_CREDENTIALS` | 401 | 로그인 실패(아이디와 비밀번호 중 무엇이 틀렸는지 구분하지 않음) |
| `UNAUTHORIZED` | 401 | 세션 없음 |
| `FORBIDDEN` | 403 | 다른 사람의 예매 조회·취소 |
| `MATCH_NOT_FOUND`, `SEAT_NOT_FOUND`, `RESERVATION_NOT_FOUND` | 404 | 대상 없음 |
| `DUPLICATE_LOGIN_ID` | 409 | 가입 시 아이디 중복(UK 위반도 이 코드로 변환) |
| `SEAT_ALREADY_RESERVED` | 409 | 조건부 UPDATE 행 수 부족 |
| `MATCH_NOT_OPEN` | 409 | 예매 기간이 아닌 경기 |
| `INVALID_RESERVATION_STATUS` | 409 | 이미 취소된 예매 취소 |
| `IDEMPOTENCY_IN_PROGRESS` | 409 | 같은 키로 처리 중인 요청 있음 |
| `IDEMPOTENCY_KEY_REUSED` | 422 | 같은 키로 다른 내용 요청 |
| `SERVICE_UNAVAILABLE` | 503 | DB 연결 실패, 락 대기 시간 초과 |
| `INTERNAL_ERROR` | 500 | 그 밖의 예외(메시지는 고정 문구, 상세는 서버 로그에만) |

---

## 4. 멱등성 키 설계

**목적**: 버튼을 두 번 누르거나, 응답을 못 받은 클라이언트가 재시도해도 **예매는 한 번만 생성**되게 합니다.

| 항목 | 설계 |
|---|---|
| 키 | 화면이 예매 시도 1회마다 UUID v4를 만들어 `Idempotency-Key` 헤더로 보냅니다. 재시도할 때는 같은 키를 다시 씁니다 |
| 범위 | `(member_id, idem_key)` 유니크. 다른 사용자의 키와 충돌하지 않습니다 |
| 요청 지문 | `request_hash = SHA-256(matchId + 정렬된 seatIds)`. 같은 키로 다른 내용을 보내면 거절합니다 |
| 저장 시점 | 예매와 **같은 트랜잭션**에서 마지막에 INSERT합니다. 실패해서 롤백되면 기록도 남지 않으므로 같은 키로 다시 시도할 수 있습니다 |
| 보관 기간 | 24시간(`expires_at`). 스케줄러가 지난 레코드를 삭제합니다 |

**같은 키로 다시 요청이 들어왔을 때**
| 상황 | 응답 |
|---|---|
| 기록 없음 | 정상 처리 |
| 기록 있음, 지문 같음 | **저장된 예매를 다시 반환**(201, 새로 만들지 않음) |
| 기록 있음, 지문 다름 | 422 `IDEMPOTENCY_KEY_REUSED` |
| 같은 키로 두 요청이 동시에 처리 중 | 두 번째 요청은 좌석 UPDATE에서 첫 번째 커밋을 기다린 뒤 0행 → 롤백됩니다. 이때 같은 키의 기록이 있으면 409 `SEAT_ALREADY_RESERVED` 대신 409 `IDEMPOTENCY_IN_PROGRESS`로 응답하고, 클라이언트가 재시도하면 저장된 결과를 받습니다. INSERT 시 UK 충돌(`DataIntegrityViolationException`)도 같은 코드로 변환합니다 |

- **좌석 조건부 UPDATE가 최종 방어선**입니다. 멱등성 처리에 버그가 있어도 좌석이 중복으로 팔리지는 않습니다.
- 가입은 `login_id` UK가 멱등성 역할을 하므로 별도 키를 쓰지 않습니다. 취소는 조건부 UPDATE(`status = 'CONFIRMED'`)로 두 번 실행돼도 결과가 같습니다.

---

## 5. 대안과 트레이드오프

| 기준 | **선택안: DB 조건부 UPDATE** | 대안 A: 비관적 락 (`SELECT … FOR UPDATE`) | 대안 B: Redis 분산 락 / 대기열 |
|---|---|---|---|
| 방식 | UPDATE 한 문장으로 확인과 변경을 동시에 | `@Lock(PESSIMISTIC_WRITE)`로 좌석을 읽고 잠근 뒤 엔티티 변경 | Redisson 락 또는 큐에 넣고 워커가 순서대로 처리 |
| 정합성 | DB가 보장 | DB가 보장 | 락 만료나 장애 시 깨질 수 있어 DB 제약이 따로 필요 |
| 성능(경합 심할 때) | 좋음. 락 유지 시간이 문장 하나 | 보통. 트랜잭션이 끝날 때까지 락 유지 | 좋음. DB 앞단에서 트래픽을 흡수 |
| 데드락 위험 | 낮음(한 문장, PK 순서) | 중간. 여러 좌석을 잠글 때 정렬 필수 | 낮음(직렬 처리) |
| 구현 난이도 | 낮음. JPQL 1개와 행 수 검사 | 낮음. JPA 스타일 그대로 | 높음. 인프라 추가, 결과를 비동기로 알려줘야 함 |
| 사용자 경험 | 즉시 성공 또는 409 | 즉시 성공 또는 409 | "처리 중" 이후 결과 통지 |
| 추가 인프라 | 없음 | 없음 | Redis 또는 메시지 브로커 |
| 도메인 로직 표현 | 상태 전이가 SQL에 있음 | 엔티티 메서드 `seat.sell()`로 표현 | 워커에 있음 |
| 적합한 규모 | 이 프로젝트(경기당 100석, DB 1대) | 경합이 낮고 도메인 로직이 복잡할 때 | 수만 명이 동시 접속하는 인기 공연 |

**선택 이유**: 경기당 100석, DB 1대 규모에서는 가장 단순하면서 정합성이 확실합니다. 기존 버그4를 가장 직접적으로 고치고, Before 측정 시나리오(동시 10명 → 1명 성공)로 그대로 검증할 수 있습니다.
**재검토 조건**: 경합 때문에 p99가 목표를 넘거나 DB CPU가 포화되면 대안 B를 앞단에 추가합니다. 그때도 조건부 UPDATE는 최종 방어선으로 유지합니다.

> 낙관적 락(`@Version`)은 경합이 심하면 재시도가 몰려서 좌석 예매에는 맞지 않습니다.

---

## 6. 실패 시나리오와 복구 절차

결제와 큐를 쓰지 않으므로 PG 타임아웃과 큐 적체 시나리오는 해당하지 않습니다. 대신 이 구조에서 실제로 생길 수 있는 실패를 다룹니다.

### 6.1 응답 유실과 중복 요청 (클라이언트 타임아웃, 더블 클릭)
| 단계 | 처리 |
|---|---|
| 상황 | 서버는 예매를 커밋했지만 응답이 사용자에게 도착하지 않음. 또는 버튼을 두 번 누름 |
| 클라이언트 | 같은 `Idempotency-Key`로 재시도합니다. 키는 예매 화면을 떠나거나 성공 응답을 받을 때까지 유지합니다 |
| 서버 | 4장 규칙에 따라 저장된 예매를 다시 반환합니다. 새 예매를 만들지 않습니다 |
| 확인 수단 | 사용자는 `GET /api/reservations/me`로 실제 예매 여부를 확인할 수 있습니다 |

### 6.2 DB 연결 실패, 풀 고갈
| 단계 | 처리 |
|---|---|
| 설정 | Hikari `maximumPoolSize` 10(기본값), `connectionTimeout` 3초. 풀 크기가 MySQL `max_connections`(151)보다 훨씬 작으므로 Before의 `Too many connections`(동시 200에서 76%)가 재현되지 않습니다 |
| 감지 | 풀에서 3초 안에 연결을 얻지 못하면 `CannotCreateTransactionException`이 발생합니다 |
| 응답 | `GlobalExceptionHandler`가 **503 `SERVICE_UNAVAILABLE`**로 변환합니다. 본문에 스택 트레이스를 넣지 않습니다 |
| 복구 | DB가 돌아오면 Hikari가 자동으로 다시 연결합니다. 앱을 재시작할 필요가 없습니다. 클라이언트는 같은 키로 재시도합니다 |
| 상태 확인 | (선택, 의존성 승인 필요) Actuator `/actuator/health`로 DB 연결 상태를 확인합니다 |

### 6.3 트랜잭션 도중 장애 (앱 종료, DB 연결 끊김)
| 단계 | 처리 |
|---|---|
| 보장 | 예매 생성, 좌석 UPDATE, 이력, 멱등 기록이 한 트랜잭션입니다. 커밋 전에 끊기면 MySQL이 전부 롤백합니다 |
| 결과 | "좌석은 팔렸는데 예매 기록이 없음" 같은 중간 상태가 생기지 않습니다. 기존 `updateSeats.jsp`는 autocommit이라 이런 상태가 생길 수 있었습니다 |
| 복구 | 클라이언트가 같은 키로 재시도합니다. 롤백됐으면 새로 처리하고, 커밋됐으면 저장된 결과를 반환합니다 |

### 6.4 데드락, 락 대기 시간 초과
| 단계 | 처리 |
|---|---|
| 예방 | 좌석 ID 정렬, UPDATE 한 문장, 짧은 트랜잭션(외부 호출 없음) |
| 발생 시 | MySQL이 한쪽을 롤백합니다(`CannotAcquireLockException`, `QueryTimeoutException`) |
| 응답 | 503 `SERVICE_UNAVAILABLE`. 클라이언트는 같은 키로 재시도합니다. 서버 자동 재시도는 하지 않습니다(spring-retry 의존성이 필요해서 보류) |

### 6.5 동시 가입 (같은 아이디)
| 단계 | 처리 |
|---|---|
| 상황 | 중복확인을 통과한 두 요청이 동시에 INSERT |
| 처리 | `login_id` UK가 두 번째 INSERT를 막습니다. `DataIntegrityViolationException`을 409 `DUPLICATE_LOGIN_ID`로 변환합니다 |
| 원칙 | 중복확인 API는 사용자 편의용이고, 최종 판단은 DB 제약이 합니다 |

### 6.6 장애 복구 후 정합성 점검
아래 쿼리 결과가 0건이어야 합니다. 테스트와 수동 점검에 씁니다.
```sql
-- SOLD인데 연결된 예매가 없거나 취소된 좌석
SELECT s.id FROM seat s LEFT JOIN reservation r ON r.id = s.reservation_id
 WHERE s.status = 'SOLD' AND (r.id IS NULL OR r.status <> 'CONFIRMED');
-- 좌석 하나에 확정된 예매가 2개 이상
SELECT rs.seat_id FROM reservation_seat rs JOIN reservation r ON r.id = rs.reservation_id
 WHERE r.status = 'CONFIRMED' GROUP BY rs.seat_id HAVING COUNT(*) > 1;
```
데이터 손실 대비: 로컬 환경에서는 `mysqldump`로 백업합니다.

---

## 7. 기술 스택과 의존성

| 구분 | 내용 | 상태 |
|---|---|---|
| 기본 | Java 17, Spring Boot 3.x, Gradle | CLAUDE.md |
| 웹·데이터 | `spring-boot-starter-web`, `spring-boot-starter-data-jpa`, `mysql-connector-j`(runtime) | CLAUDE.md |
| 보안 | `spring-boot-starter-security` | 승인됨 |
| 검증 | `spring-boot-starter-validation` | 승인됨 |
| 마이그레이션 | `flyway-core`, `flyway-mysql` | 승인됨 |
| 테스트 | `spring-boot-starter-test`, `spring-security-test` | 승인 필요(테스트 전용) |
| 편의 | `lombok` | **승인 필요**. 위 코드 뼈대는 Lombok을 가정합니다. 쓰지 않으면 생성자와 getter를 직접 작성합니다 |
| 선택 | `spring-boot-starter-actuator` | 승인 필요(6.2 상태 확인용, 없어도 됨) |

**테스트 DB**: 동시성 테스트는 H2가 아닌 **로컬 MySQL의 테스트 전용 스키마**로 실행합니다. H2는 락 동작이 MySQL과 달라서 동시성 검증 결과를 믿을 수 없습니다.

---

## 8. 검증 계획
| 검증 | 방법 | 대응하는 Before 지표 |
|---|---|---|
| 동시 예매 | `ReservationConcurrencyTest`: 스레드 10개가 같은 좌석 예매 → 성공 1건, `reservation_seat` 1건 | 10/10 성공 → 1/10 |
| 순차 재예매 | 판매된 좌석 재예매 → 409 | success → 409 |
| 멱등성 | 같은 키로 2회 요청 → 예매 1건, 같은 응답 | 새 항목 |
| 취소 후 재판매 | 취소 → 좌석 AVAILABLE → 다른 사용자 예매 성공 | 새 항목 |
| 연결 고갈 | `bench_before.sh`의 URL만 바꿔 동시 200 | DB 에러 76% → 0% |
| 에러 상태 코드 | 실패 응답이 4xx/5xx이고 본문에 스택 트레이스 없음 | 200 → 4xx/5xx |
| 중복확인, 로그아웃 | 통합 테스트 | 500 → 200, 세션 유지 → 무효화 |
| 정합성 | 6.6 쿼리 0건 | 새 항목 |

## 9. 단계별 진행
1. **기반**: `project/` → `legacy/` 이동, Gradle 프로젝트 생성, `global`(BaseTimeEntity, 예외 처리, SecurityConfig), Flyway `V1__init.sql`
2. **회원, 인증**: 가입, 중복확인, 로그인, 로그아웃, 내 정보 (버그 1, 3, 보안 1~3)
3. **경기, 좌석**: 경기 목록·상세, 좌석 현황, 시드 데이터 (버그 2, 5)
4. **예매**: 조건부 UPDATE, 멱등성, 동시성 테스트, 내 예매, 취소 (버그 4)
5. **After 측정**: `04-after.md` (구현 과정 기록은 `03-implementation-report.md`)

## 10. 결정 기록
| 날짜 | 결정 |
|---|---|
| 2026-12-18 | 결제(PG)와 비동기 큐는 넣지 않는다 |
| 2026-12-18 | 좌석 상태를 boolean `occupied` 대신 enum `status`로 한다. 결제가 없으므로 값은 `AVAILABLE`/`SOLD` |
| 2026-12-18 | 의존성 추가 승인: security, validation, flyway |
| 2026-12-18 | 인증은 세션 방식(Spring Security)으로 한다 |
| 2026-12-18 | 좌석 번호를 `seat_row`(A~J) + `seat_number`(1~10)로 나눠 저장한다. 전 좌석 10,000원 |
| 2026-12-18 | 시드 경기 날짜: 지난 4경기는 2026년 6월 `CLOSED`, 예정 6경기는 2027년 6~7월 `OPEN` |
| 2026-12-18 | `MatchServiceImpl`의 잔여석 집계는 `SeatRepository`를 직접 쓴다(순환 참조 방지) |

## 11. 남은 확인 사항
1. **Lombok, 테스트 의존성 승인** (7장)
2. **CSRF 토큰 헤더**: 화면 담당과 합의 필요 (1.5)
3. **화면 구조**: 서버가 JSON API만 제공하므로 기존 JSP 화면은 `fetch` 호출 방식으로 바뀌어야 합니다
