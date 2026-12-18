package com.seongbe.ticketing.reservation.repository;

import com.seongbe.ticketing.reservation.domain.Reservation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    List<Reservation> findByMemberIdOrderByCreatedAtDesc(Long memberId);

    /**
     * 취소: 본인의 CONFIRMED 예매만 CANCELLED로 바꾼다. (설계 3.1)
     * 반환값 0 = 이미 취소됐거나 동시에 다른 요청이 먼저 취소함.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Reservation r
               SET r.status = com.seongbe.ticketing.reservation.domain.ReservationStatus.CANCELLED,
                   r.cancelledAt = LOCAL DATETIME,
                   r.updatedAt = LOCAL DATETIME
             WHERE r.id = :reservationId
               AND r.memberId = :memberId
               AND r.status = com.seongbe.ticketing.reservation.domain.ReservationStatus.CONFIRMED
            """)
    int cancelIfConfirmed(@Param("reservationId") Long reservationId, @Param("memberId") Long memberId);
}
