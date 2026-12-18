# 프로젝트 규칙

## 작업 방식 (가장 중요)
1. 코드를 바로 고치지 않는다. 먼저 아래 형식으로 제안하고 내 승인("ㅇㅋ", "진행")을 기다린다.
   - 바꿀 파일 목록
   - 무엇을 왜 바꾸는지 (파일당 1~2줄)
   - 확신이 없거나 위험한 부분
2. 승인받은 범위만 수정한다. 범위 밖 수정이 필요해지면 멈추고 다시 묻는다.
3. 수정 후 실행한 검증(빌드, 테스트)과 결과를 짧게 보고한다. 검증을 못 했으면 못 했다고 쓴다.
4. 이 파일에 적힌 내용은 다시 묻지 않는다. 내가 같은 지시를 두 번 하면, 이 파일에 추가할 문장을 제안한다.
5. 답변은 짧게. 개념 설명은 내가 물을 때만.

## 프로젝트 개요
- 2024년 수업 팀 프로젝트(JSP/Servlet, 경기 좌석 예매 사이트)를 Spring Boot로 옮기는 중
- 옮길 범위: 회원(가입, 로그인), 경기, 좌석 조회, 예매. 게시판, 영상, 캘린더는 건드리지 않는다
- 기존 JSP 코드는 `legacy/`에 있다. 읽기 전용이며 참고만 한다

## 기술 스택
Java 17, Spring Boot 3.x, Spring Data JPA, MySQL 8, JUnit 5, Gradle
- 인증: Spring Security 세션 방식. 스키마: Flyway(`ddl-auto=validate`). 요청 검증: Bean Validation
- 결제(PG), 메시지 큐는 쓰지 않는다
- 설계 문서: `docs/migration/02-architecture-draft.md` (API, 스키마, ErrorCode, 실패 시나리오)

## 폴더 구조
```
src/main/java/com/seongbe/ticketing/
├─ member/        controller, service, repository, domain, dto
├─ match/
├─ seat/
├─ reservation/
└─ global/        exception, config, util
```
- 도메인별 패키지. 새 코드는 해당 도메인 폴더 안에만 만든다
- 도메인 사이 참조는 Service를 통해서만 한다 (다른 도메인의 Repository 직접 호출 금지)
  - 예외: `MatchServiceImpl`의 잔여석 집계는 `SeatRepository`를 직접 쓴다 (`SeatService` → `MatchService` 순환 참조 방지, 2026-12-18 결정)

## 코드 패턴
- Controller: `@Valid` 요청 검증과 응답 변환만. 비즈니스 로직 금지
- Service: 인터페이스 + `Impl` 클래스(예: `ReservationService` / `ReservationServiceImpl`). 비즈니스 로직과 `@Transactional`은 Impl에 둔다. 조회 전용은 `@Transactional(readOnly = true)`
- Entity: JPA 어노테이션, `global/common`의 `BaseTimeEntity` 상속. setter 대신 의미 있는 메서드
- Repository: Spring Data JPA. 여러 요청이 동시에 상태를 바꿀 수 있는 쿼리는 `@Modifying` 조건부 UPDATE로 쓰고, 반환값(영향받은 행 수)을 반드시 검사한다
- DTO: `record`. Entity를 응답으로 직접 반환하지 않는다
- 예외: `global/exception`의 `BusinessException` + `ErrorCode` enum. `GlobalExceptionHandler`가 `ErrorResponse(code, message)`로 변환한다. 응답에 스택 트레이스를 넣지 않는다
- 비밀번호: BCrypt. 평문 저장과 로그 출력 금지
- DB 계정 같은 설정값은 `application-local.yml`(커밋 제외)에 둔다. 코드에 하드코딩 금지

## 핵심 비즈니스 규칙: 좌석 예매
- 좌석은 경기(`match_id`)별로 따로 존재한다
- 좌석 상태는 enum `status`(`AVAILABLE`/`SOLD`)
- 예매는 `UPDATE seat SET status = 'SOLD', reservation_id = ? WHERE match_id = ? AND id IN (...) AND status = 'AVAILABLE'`로 처리하고, 영향받은 행 수가 요청 좌석 수보다 적으면 `SEAT_ALREADY_RESERVED` 예외. 좌석 id는 정렬해서 넘긴다
- 좌석 점유, 예매 기록, 멱등 기록 저장은 하나의 트랜잭션으로 묶는다
- 예매 요청은 `Idempotency-Key` 헤더 필수. `(member_id, idem_key)` 유니크, 같은 키 재요청이면 저장된 결과를 반환한다
- 이 규칙을 바꾸는 수정은 반드시 먼저 묻는다

## 테스트
- 위치: `src/test/java`, 대상과 같은 패키지
- 이름: `메서드명_상황_기대결과` (한글 허용)
- 동시성: `ReservationConcurrencyTest`에서 같은 좌석에 동시 요청 → 성공 1건 검증

## 하지 말 것
- `legacy/` 수정
- 승인 없는 의존성 추가
- 요청하지 않은 리팩토링, 포맷팅 일괄 변경
- push