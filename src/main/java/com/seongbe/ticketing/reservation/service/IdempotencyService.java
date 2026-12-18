package com.seongbe.ticketing.reservation.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface IdempotencyService {

    /** 요청 지문: SHA-256(경기 id + 정렬된 좌석 id) */
    String fingerprint(Long matchId, List<Long> sortedSeatIds);

    /**
     * 같은 키로 이미 완료된 예매의 id. 없으면 empty.
     * 같은 키인데 지문이 다르면 IDEMPOTENCY_KEY_REUSED.
     */
    Optional<Long> findCompletedReservationId(Long memberId, String idemKey, String requestHash);

    /** 예매와 같은 트랜잭션에서 마지막에 저장한다. UK 충돌이면 IDEMPOTENCY_IN_PROGRESS */
    void save(Long memberId, String idemKey, String requestHash, Long reservationId);

    /** 새 트랜잭션에서 확인한다. 다른 요청이 방금 커밋한 기록도 보인다 (REPEATABLE READ 스냅샷 회피) */
    boolean existsInNewTransaction(Long memberId, String idemKey);

    /** 만료된 기록 삭제. 반환값 = 삭제한 행 수 */
    int deleteExpired(LocalDateTime now);
}
