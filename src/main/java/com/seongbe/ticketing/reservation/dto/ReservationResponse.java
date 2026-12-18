package com.seongbe.ticketing.reservation.dto;

import com.seongbe.ticketing.reservation.domain.Reservation;
import com.seongbe.ticketing.reservation.domain.ReservationStatus;
import java.time.LocalDateTime;
import java.util.List;

public record ReservationResponse(Long id, Long matchId, String matchTitle, ReservationStatus status, int totalAmount,
                                  List<ReservedSeatResponse> seats,
                                  LocalDateTime createdAt, LocalDateTime cancelledAt) {

    public static ReservationResponse of(Reservation reservation, String matchTitle, List<ReservedSeatResponse> seats) {
        return new ReservationResponse(reservation.getId(), reservation.getMatchId(), matchTitle, reservation.getStatus(),
                reservation.getTotalAmount(), seats, reservation.getCreatedAt(), reservation.getCancelledAt());
    }
}
