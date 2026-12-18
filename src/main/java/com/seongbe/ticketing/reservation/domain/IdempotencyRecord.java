package com.seongbe.ticketing.reservation.domain;

import com.seongbe.ticketing.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** (member_id, idem_key) 유니크. 같은 키로 다시 요청하면 저장된 예매를 돌려준다 (설계 4장) */
@Entity
@Table(name = "idempotency_record")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IdempotencyRecord extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "idem_key", nullable = false, length = 64)
    private String idemKey;

    /** SHA-256(경기 id + 정렬된 좌석 id). 같은 키로 다른 내용을 보냈는지 판별한다 */
    @Column(name = "request_hash", nullable = false, length = 64, columnDefinition = "char(64)")
    private String requestHash;

    @Column(name = "reservation_id", nullable = false)
    private Long reservationId;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    private IdempotencyRecord(Long memberId, String idemKey, String requestHash, Long reservationId,
                              LocalDateTime expiresAt) {
        this.memberId = memberId;
        this.idemKey = idemKey;
        this.requestHash = requestHash;
        this.reservationId = reservationId;
        this.expiresAt = expiresAt;
    }

    public static IdempotencyRecord create(Long memberId, String idemKey, String requestHash, Long reservationId,
                                           LocalDateTime expiresAt) {
        return new IdempotencyRecord(memberId, idemKey, requestHash, reservationId, expiresAt);
    }

    public boolean isSameRequest(String requestHash) {
        return this.requestHash.equals(requestHash);
    }

    public boolean isExpired(LocalDateTime now) {
        return expiresAt.isBefore(now);
    }
}
