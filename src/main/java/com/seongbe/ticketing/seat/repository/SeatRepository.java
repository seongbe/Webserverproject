package com.seongbe.ticketing.seat.repository;

import com.seongbe.ticketing.seat.domain.Seat;
import com.seongbe.ticketing.seat.domain.SeatStatus;
import com.seongbe.ticketing.seat.dto.AvailableSeatCount;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatRepository extends JpaRepository<Seat, Long> {

    /** 열은 문자, 번호는 숫자로 정렬된다: A1, A2, ..., A10, B1, ... */
    List<Seat> findByMatchIdOrderBySeatRowAscSeatNumberAsc(Long matchId);

    List<Seat> findByMatchIdAndIdIn(Long matchId, Collection<Long> ids);

    List<Seat> findByIdIn(Collection<Long> ids);

    long countByMatchIdAndStatus(Long matchId, SeatStatus status);

    @Query("""
            SELECT new com.seongbe.ticketing.seat.dto.AvailableSeatCount(s.match.id, COUNT(s))
              FROM Seat s
             WHERE s.status = :status
             GROUP BY s.match.id
            """)
    List<AvailableSeatCount> countByStatusGroupByMatch(@Param("status") SeatStatus status);

    /**
     * 예매: 확인(status = AVAILABLE)과 변경을 한 문장으로 처리한다. (설계 3.1)
     * 반환값 = 실제로 SOLD로 바뀐 행 수. 호출하는 쪽에서 요청 좌석 수와 반드시 비교한다.
     * 벌크 UPDATE는 Auditing이 동작하지 않으므로 updatedAt을 직접 넣는다.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Seat s
               SET s.status = com.seongbe.ticketing.seat.domain.SeatStatus.SOLD,
                   s.reservationId = :reservationId,
                   s.updatedAt = LOCAL DATETIME
             WHERE s.match.id = :matchId
               AND s.id IN :seatIds
               AND s.status = com.seongbe.ticketing.seat.domain.SeatStatus.AVAILABLE
            """)
    int sellIfAvailable(@Param("matchId") Long matchId,
                        @Param("seatIds") Collection<Long> seatIds,
                        @Param("reservationId") Long reservationId);

    /** 취소: 이 예매가 점유한 좌석만 되돌린다. 반환값 = 되돌린 행 수 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Seat s
               SET s.status = com.seongbe.ticketing.seat.domain.SeatStatus.AVAILABLE,
                   s.reservationId = NULL,
                   s.updatedAt = LOCAL DATETIME
             WHERE s.reservationId = :reservationId
               AND s.status = com.seongbe.ticketing.seat.domain.SeatStatus.SOLD
            """)
    int releaseByReservationId(@Param("reservationId") Long reservationId);
}
