package com.seongbe.ticketing.reservation.domain;

import com.seongbe.ticketing.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 회원/경기는 객체 연관관계 대신 id만 저장한다. 다른 도메인 Entity에 직접 묶이지 않게 하기 위해서다.
 * 취소(상태 변경)는 동시 취소를 막기 위해 ReservationRepository의 조건부 UPDATE로 한다.
 */
@Entity
@Table(name = "reservation")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Reservation extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "match_id", nullable = false)
    private Long matchId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Column(name = "total_amount", nullable = false)
    private int totalAmount;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    private Reservation(Long memberId, Long matchId, int totalAmount) {
        this.memberId = memberId;
        this.matchId = matchId;
        this.totalAmount = totalAmount;
        this.status = ReservationStatus.CONFIRMED; // 결제가 없으므로 생성 즉시 확정 (설계 2.2)
    }

    public static Reservation confirm(Long memberId, Long matchId, int totalAmount) {
        return new Reservation(memberId, matchId, totalAmount);
    }

    public boolean isOwnedBy(Long memberId) {
        return this.memberId.equals(memberId);
    }
}
