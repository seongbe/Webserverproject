package com.seongbe.ticketing.reservation.dto;

/** price는 예매 시점 가격(reservation_seat.price) */
public record ReservedSeatResponse(Long seatId, String seatRow, int seatNumber, int price) {
}
