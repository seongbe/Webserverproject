package com.seongbe.ticketing.seat.dto;

import java.util.List;

public record SeatListResponse(Long matchId, int totalSeats, long availableSeats, List<SeatResponse> seats) {
}
