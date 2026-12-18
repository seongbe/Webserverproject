package com.seongbe.ticketing.reservation.controller;

import com.seongbe.ticketing.auth.LoginMember;
import com.seongbe.ticketing.reservation.dto.ReservationRequest;
import com.seongbe.ticketing.reservation.dto.ReservationResponse;
import com.seongbe.ticketing.reservation.service.ReservationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "예매")
@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    /** 같은 Idempotency-Key로 다시 보내면 새로 만들지 않고 저장된 예매를 201로 돌려준다 */
    @Operation(summary = "예매 (Idempotency-Key 헤더 필수, 최대 4석)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse reserve(@AuthenticationPrincipal LoginMember loginMember,
                                       @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 64) String idempotencyKey,
                                       @Valid @RequestBody ReservationRequest request) {
        return reservationService.reserve(loginMember.getMemberId(), idempotencyKey, request);
    }

    @Operation(summary = "내 예매 목록")
    @GetMapping("/me")
    public List<ReservationResponse> findMyReservations(@AuthenticationPrincipal LoginMember loginMember) {
        return reservationService.findMyReservations(loginMember.getMemberId());
    }

    @Operation(summary = "예매 상세 (본인만)")
    @GetMapping("/{reservationId}")
    public ReservationResponse findMyReservation(@AuthenticationPrincipal LoginMember loginMember,
                                                 @PathVariable Long reservationId) {
        return reservationService.findMyReservation(loginMember.getMemberId(), reservationId);
    }

    @Operation(summary = "예매 취소 (본인만)")
    @PostMapping("/{reservationId}/cancel")
    public ReservationResponse cancel(@AuthenticationPrincipal LoginMember loginMember,
                                      @PathVariable Long reservationId) {
        return reservationService.cancel(loginMember.getMemberId(), reservationId);
    }
}
