package com.seongbe.ticketing.seat.dto;

import com.seongbe.ticketing.seat.domain.Seat;
import com.seongbe.ticketing.seat.domain.SeatStatus;

/** 누가 예매했는지(reservationId)는 내보내지 않는다 */
public record SeatResponse(Long id, String seatRow, int seatNumber, int price, SeatStatus status) {

    public static SeatResponse from(Seat seat) {
        return new SeatResponse(seat.getId(), seat.getSeatRow(), seat.getSeatNumber(),
                seat.getPrice(), seat.getStatus());
    }
}
