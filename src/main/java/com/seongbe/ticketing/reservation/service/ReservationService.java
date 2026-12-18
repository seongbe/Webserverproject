package com.seongbe.ticketing.reservation.service;

import com.seongbe.ticketing.reservation.dto.ReservationRequest;
import com.seongbe.ticketing.reservation.dto.ReservationResponse;
import java.util.List;

public interface ReservationService {

    ReservationResponse reserve(Long memberId, String idempotencyKey, ReservationRequest request);

    List<ReservationResponse> findMyReservations(Long memberId);

    ReservationResponse findMyReservation(Long memberId, Long reservationId);

    ReservationResponse cancel(Long memberId, Long reservationId);
}
