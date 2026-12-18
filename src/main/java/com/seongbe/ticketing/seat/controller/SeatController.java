package com.seongbe.ticketing.seat.controller;

import com.seongbe.ticketing.seat.dto.SeatListResponse;
import com.seongbe.ticketing.seat.service.SeatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "좌석")
@RestController
@RequiredArgsConstructor
public class SeatController {

    private final SeatService seatService;

    @Operation(summary = "좌석 현황 (로그인 필요)")
    @GetMapping("/api/matches/{matchId}/seats")
    public SeatListResponse getSeats(@PathVariable Long matchId) {
        return seatService.getSeats(matchId);
    }
}
