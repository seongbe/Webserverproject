package com.seongbe.ticketing.seat.dto;

import com.seongbe.ticketing.seat.domain.Seat;

/** 다른 도메인(예매)에 넘기는 좌석 정보. 상태는 포함하지 않는다 */
public record SeatInfo(Long id, String seatRow, int seatNumber, int price) {

    public static SeatInfo from(Seat seat) {
        return new SeatInfo(seat.getId(), seat.getSeatRow(), seat.getSeatNumber(), seat.getPrice());
    }
}
