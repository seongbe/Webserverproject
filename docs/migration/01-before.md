# 마이그레이션 전(Before) 기록: JSP 버전

측정일: 2026-12-18 · 브랜치: `docs/before-baseline` · 측정 스크립트: [`scripts/bench_before.sh`](../../scripts/bench_before.sh)

## 1. 실행 환경

| 항목 | 값 |
|---|---|
| 서버 | Apache Tomcat 10.1.63 (Homebrew `tomcat@10`), JVM 27.0.1 |
| DB | MySQL (Homebrew), `ProjectDB`, `max_connections=151` |
| 장비 | MacBook Pro, CPU 10코어. 서버, DB, 부하 도구가 모두 같은 머신에서 실행됨 |
| 배포 | `conf/Catalina/localhost/project.xml`로 `src/main/webapp`을 context `/project`에 직접 연결 |
| 부하 도구 | ApacheBench (`ab`), keep-alive |

> Spring 버전도 **같은 장비, 같은 JVM, 같은 스크립트**로 측정해야 비교할 수 있다. Tomcat은 Homebrew 의존성 때문에 JDK 17이 아니라 JVM 27로 실행되었다.

## 2. 구조

### 2.1 아키텍처 (Model 1)
JSP 한 파일이 화면, 비즈니스 로직, DB 접근을 모두 맡는다. Controller, Service, Repository 계층이 없다.

```mermaid
flowchart LR
    B[Browser] -->|HTTP| JSP["JSP 페이지<br/>(HTML + Java + SQL)"]
    JSP -->|"DriverManager.getConnection()<br/>요청마다 새 연결"| DB[(MySQL)]
    JSP -->|include| H["header / footer JSP<br/>(각각 완전한 &lt;html&gt; 문서)"]
```

### 2.2 회원 흐름
```mermaid
sequenceDiagram
    actor U as 사용자
    participant I as insert.jsp
    participant IP as insert_process.jsp
    participant L as login.jsp
    participant LP as login_process.jsp
    participant DB as MySQL
    U->>I: 가입 폼
    I->>IP: POST username, passwd(평문), name, phone, sex
    IP->>DB: INSERT LoginUser
    IP-->>U: 302 → login_sucess.jsp
    U->>L: 로그인 폼
    L->>LP: POST username, passwd
    LP->>DB: SELECT ... WHERE username=? AND passwd=?
    LP->>LP: session.setAttribute("username")
    LP-->>U: 성공 페이지 (버튼 → mainAfterLogin.jsp)
```
- 아이디 중복확인 `checkUsername.jsp`는 **HTTP 500**이다. `rs.next() === true`는 Java 문법이 아니어서 컴파일되지 않는다.
- 로그아웃 `logout.jsp`는 redirect만 하고 `session.invalidate()`를 하지 않는다. 로그아웃 후에도 로그인 상태가 유지된다.

### 2.3 예매 흐름
```mermaid
sequenceDiagram
    actor U as 사용자
    participant T as ticket_page.jsp
    participant TB as ticket_buy_page.jsp
    participant US as updateSeats.jsp
    participant D as ticket_buy_detail_page.jsp
    participant DB as MySQL
    U->>T: 경기 일정 (HTML 하드코딩)
    T->>TB: 경기예매 (경기 구분 파라미터 없음)
    TB->>DB: SELECT seat_id, is_occupied FROM seats
    TB-->>U: 좌석 100개 렌더링
    U->>US: fetch POST seats=1,2,...
    US->>DB: UPDATE seats SET is_occupied=TRUE WHERE seat_id=? (조건, 트랜잭션 없음)
    US->>DB: INSERT user_seats(username, seat_id)
    US-->>U: "success"
    U->>D: 구매 상세
    D->>DB: SELECT FROM user_seats (⚠️ 다른 DB seongdb 접속 → 실패)
```

### 2.4 페이지 목록 (현재의 "API")
| URL (`/project/viewmodel/...`) | 메서드 | 역할 | DB | 비로그인 시 | 로그인 시 |
|---|---|---|---|---|---|
| `main.jsp` | GET | 메인 | - | 200 | 200 |
| `onborading/insert_process.jsp` | POST | 회원가입 | INSERT LoginUser | 302 | - |
| `onborading/checkUsername.jsp` | GET | 아이디 중복확인 | SELECT LoginUser | **500** | **500** |
| `onborading/login_process.jsp` | POST | 로그인 | SELECT LoginUser | 200 | - |
| `onborading/logout.jsp` | GET | 로그아웃 | - | 302 (세션 유지됨) | |
| `page/ticket_buy_page.jsp` | GET | 좌석 조회 | SELECT seats | 302 | 200 |
| `page/updateSeats.jsp` | POST | 좌석 예매 | UPDATE seats, INSERT user_seats | `no_seats_or_user` | `success` |
| `page/mypage.jsp` | GET | 예매 확인 | seongdb.user_seats | 200 | **DB 접속 실패** |
| `page/ticket_buy_detail_page.jsp` | GET | 구매 상세 | seongdb.user_seats | 302 | **DB 접속 실패** |
| `page/introduce_page.jsp` | GET | 동아리 소개 | seongdb.club_info | 302 | 200 (내용 없음, 예외를 삼킴) |
| `page/other_page.jsp` | GET | 게시판 목록 | SELECT BOARD | 302 | 200 |
| `addPost` (AddPostServlet) | POST | 글쓰기 | - | 컴파일 안 됨 (`webapp/` 아래 위치, `javax.*` 사용) | |

비로그인 상태에서 302가 나는 페이지들은 헤더에서 `sendRedirect`를 호출하지만 **JSP 본문 실행은 멈추지 않는다.** 그래서 비로그인 요청에도 DB 쿼리가 실행된다.

### 2.5 테이블
```mermaid
erDiagram
    LoginUser ||..o{ user_seats : "username (FK 없음)"
    seats ||..o{ user_seats : "seat_id (FK 없음)"
    LoginUser { varchar username PK
                varchar passwd "평문"
                varchar name
                varchar phone
                varchar sex }
    seats { int seat_id PK
            boolean is_occupied }
    user_seats { int id PK
                 varchar username
                 int seat_id }
    BOARD { int NUM PK
            varchar NAME
            varchar SUBJECT
            varchar CONTENT
            date CREATED }
    club_info { int id PK
                varchar category
                text content }
```
- **경기(match) 테이블이 없다.** 모든 경기가 좌석 100개 하나를 공유한다.
- 외래 키, 유니크 제약이 없다. 같은 좌석에 예매 기록이 여러 개 생길 수 있다.
- `user_seats`는 저장소에 생성 SQL이 없어서 측정을 위해 코드 기준으로 만들었다.
- 코드가 `ProjectDB`(root/1234)와 `seongdb`(다른 비밀번호) 두 DB를 섞어 쓴다.

## 3. 측정 결과

### 3.1 예매 정합성 ❌
| 시나리오 | 결과 | 기대값 |
|---|---|---|
| 10명이 좌석 1번을 **동시에** 예매 | `success` 10/10, 소유 기록 10건 | 1명 성공, 기록 1건 |
| 이미 팔린 좌석 1번을 **순차로** 재예매 | `success` | 실패 |

**동시성 이전에 검증 로직이 없다.** `UPDATE ... WHERE seat_id=?`는 이미 `TRUE`인 행도 1행 갱신으로 처리하므로, 한 명씩 순서대로 요청해도 중복 판매된다. 그래서 After에서는 두 가지를 모두 확인해야 한다.
1. 순차 재예매 거절 (조건부 UPDATE: `AND is_occupied = FALSE`, 갱신 행 수 0이면 실패)
2. 동시 예매 시 1명만 성공 (조건부 UPDATE + `@Transactional`, 또는 `(match_id, seat_id)` 유니크 제약)

### 3.2 응답 시간 / 처리량 (n=2000, c=20)
같은 날 2회 측정했고, 2회차(JVM 예열 후) 결과다. 1회차는 DB 페이지 rps가 약 2,000~3,300으로 더 낮았다.

| 엔드포인트 | rps | mean | p50 | p95 | p99 | 실패 | 새 DB 연결 수 |
|---|---|---|---|---|---|---|---|
| main.jsp (DB 없음) | 67,074 | 0.30ms | 0ms | 1ms | 2ms | 0 | 0 |
| 로그인 POST | 3,638 | 5.50ms | 3ms | 11ms | 78ms | 0 | **2000** |
| 좌석 조회 | 4,265 | 4.69ms | 4ms | 8ms | 28ms | 0 | **2000** |
| 게시판 목록 | 4,610 | 4.34ms | 3ms | 6ms | 94ms | 0 | **2000** |

- **요청 1건마다 DB 연결 1개를 새로 만든다** (커넥션 풀 없음). DB를 쓰는 페이지는 DB 없는 페이지보다 처리량이 약 15배 낮다.
- p99가 p50보다 10~30배 튄다. 연결을 새로 만드는 비용 때문으로 추정된다 (검증 필요).

### 3.3 고부하 (좌석 조회, 동시 200, 1000건)
| 지표 | 값 |
|---|---|
| `Too many connections` 에러 | **760 / 1000** (1회차 787) |
| 에러 응답의 HTTP 상태 | **전부 200** (스택 트레이스가 본문에 출력됨) |

- MySQL `max_connections`(151)를 넘으면 요청이 실패한다. 커넥션 풀이 있으면 연결 수가 풀 크기로 제한되어 이 문제가 생기지 않아야 한다.
- 에러가 200으로 나가므로 상태 코드 기반 모니터링이나 ab의 실패 집계로는 잡히지 않는다. ab에서는 응답 길이 불일치로만 집계된다.

## 4. After에서 비교할 지표

| 지표 | Before | After 목표 |
|---|---|---|
| 동시 예매 10명, 같은 좌석 | 10명 성공 | 1명 성공 |
| 순차 재예매 | 성공 | 실패 (409 등) |
| 요청당 새 DB 연결 | 1개 | 0개 (HikariCP 풀 재사용) |
| 동시 200에서 DB 에러 | 76~79% | 0% |
| 에러 응답 상태 코드 | 200 | 4xx / 5xx |
| 아이디 중복확인 | 500 | 정상 |
| 로그아웃 | 세션 유지 | 세션 무효화 |
| 좌석 조회 rps / p99 (c=20) | 4,265 / 28ms | 같은 스크립트로 측정 |

## 5. 다시 측정하는 법
```bash
/opt/homebrew/opt/tomcat@10/bin/catalina run      # 별도 터미널
./scripts/bench_before.sh                          # BASE=... 로 대상 URL 변경 가능
```
Spring 버전은 URL 구조가 달라지므로 스크립트 상단의 `*_URL` 변수를 After용으로 바꿔서 실행한다.
