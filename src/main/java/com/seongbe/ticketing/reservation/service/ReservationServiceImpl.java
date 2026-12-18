package com.seongbe.ticketing.reservation.service;

import com.seongbe.ticketing.global.exception.BusinessException;
import com.seongbe.ticketing.global.exception.ErrorCode;
import com.seongbe.ticketing.match.service.MatchService;
import com.seongbe.ticketing.reservation.domain.Reservation;
import com.seongbe.ticketing.reservation.domain.ReservationSeat;
import com.seongbe.ticketing.reservation.dto.ReservationRequest;
import com.seongbe.ticketing.reservation.dto.ReservationResponse;
import com.seongbe.ticketing.reservation.dto.ReservedSeatResponse;
import com.seongbe.ticketing.reservation.repository.ReservationRepository;
import com.seongbe.ticketing.reservation.repository.ReservationSeatRepository;
import com.seongbe.ticketing.seat.dto.SeatInfo;
import com.seongbe.ticketing.seat.service.SeatService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationServiceImpl implements ReservationService {

    private final ReservationRepository reservationRepository;
    private final ReservationSeatRepository reservationSeatRepository;
    // 다른 도메인은 Service로만 호출한다 (CLAUDE.md)
    private final SeatService seatService;
    private final MatchService matchService;
    private final IdempotencyService idempotencyService;

    /**
     * 좌석 점유, 예매 기록, 멱등 기록을 트랜잭션 하나로 묶는다. 중간에 예외가 나면 전부 롤백된다.
     * timeout = 3: 락 대기가 길어지면 503으로 응답하고 클라이언트가 같은 키로 재시도한다 (설계 3.1, 6.4)
     */
    @Override
    @Transactional(timeout = 3)
    public ReservationResponse reserve(Long memberId, String idempotencyKey, ReservationRequest request) {
        Long matchId = request.matchId();
        List<Long> seatIds = request.sortedDistinctSeatIds();
        String requestHash = idempotencyService.fingerprint(matchId, seatIds);

        // 1) 같은 키로 이미 성공한 요청이면 저장된 예매를 그대로 돌려준다
        Optional<Long> completed = idempotencyService.findCompletedReservationId(memberId, idempotencyKey, requestHash);
        if (completed.isPresent()) {
            return toResponse(findReservation(completed.get()));
        }

        // 2) 경기 확인 → 3) 좌석이 이 경기의 것인지 확인하고 가격 합계
        matchService.validateOpen(matchId);
        List<SeatInfo> seats = seatService.getSeatsInMatch(matchId, seatIds);
        int totalAmount = seats.stream().mapToInt(SeatInfo::price).sum();

        // 4) 예매 생성 (IDENTITY 전략이라 save 시점에 INSERT되어 id가 생긴다)
        Reservation reservation = reservationRepository.save(Reservation.confirm(memberId, matchId, totalAmount));

        // 5) 좌석 점유: 조건부 UPDATE. 하나라도 이미 팔렸으면 예외 → 전체 롤백
        try {
            seatService.sell(matchId, seatIds, reservation.getId());
        } catch (BusinessException e) {
            if (e.getErrorCode() == ErrorCode.SEAT_ALREADY_RESERVED
                    && idempotencyService.existsInNewTransaction(memberId, idempotencyKey)) {
                // 같은 키의 다른 요청이 방금 성공함. 재시도하면 그 결과를 받는다 (설계 4장)
                throw new BusinessException(ErrorCode.IDEMPOTENCY_IN_PROGRESS);
            }
            throw e;
        }

        // 6) 예매 좌석 이력 (예매 시점 가격) → 7) 멱등 기록
        reservationSeatRepository.saveAll(seats.stream()
                .map(seat -> ReservationSeat.of(reservation.getId(), seat.id(), seat.price()))
                .toList());
        idempotencyService.save(memberId, idempotencyKey, requestHash, reservation.getId());

        List<ReservedSeatResponse> seatResponses = seats.stream()
                .map(seat -> new ReservedSeatResponse(seat.id(), seat.seatRow(), seat.seatNumber(), seat.price()))
                .toList();
        String matchTitle = matchService.findTitles(List.of(matchId)).get(matchId);
        return ReservationResponse.of(reservation, matchTitle, seatResponses);
    }

    @Override
    public List<ReservationResponse> findMyReservations(Long memberId) {
        return toResponses(reservationRepository.findByMemberIdOrderByCreatedAtDesc(memberId));
    }

    @Override
    public ReservationResponse findMyReservation(Long memberId, Long reservationId) {
        return toResponse(findOwnedReservation(memberId, reservationId));
    }

    @Override
    @Transactional(timeout = 3)
    public ReservationResponse cancel(Long memberId, Long reservationId) {
        findOwnedReservation(memberId, reservationId);

        // 조건부 UPDATE: CONFIRMED일 때만 취소된다. 0이면 이미 취소됨 (동시 취소 포함)
        int cancelled = reservationRepository.cancelIfConfirmed(reservationId, memberId);
        if (cancelled == 0) {
            throw new BusinessException(ErrorCode.INVALID_RESERVATION_STATUS);
        }

        int released = seatService.release(reservationId);
        int reservedSeatCount = reservationSeatRepository.findByReservationIdIn(List.of(reservationId)).size();
        if (released != reservedSeatCount) {
            // 데이터 불일치 신호. 취소 자체는 진행하고, 6.6 정합성 점검 쿼리로 확인한다
            log.warn("Seat release mismatch: reservationId={}, released={}, expected={}",
                    reservationId, released, reservedSeatCount);
        }

        // 조건부 UPDATE가 영속성 컨텍스트를 비웠으므로 다시 읽으면 바뀐 상태가 보인다
        return toResponse(findReservation(reservationId));
    }

    private Reservation findReservation(Long reservationId) {
        return reservationRepository.findById(reservationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
    }

    private Reservation findOwnedReservation(Long memberId, Long reservationId) {
        Reservation reservation = findReservation(reservationId);
        if (!reservation.isOwnedBy(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return reservation;
    }

    private ReservationResponse toResponse(Reservation reservation) {
        return toResponses(List.of(reservation)).get(0);
    }

    /** 예매 여러 건의 좌석과 경기 제목을 쿼리 3번(이력, 좌석, 경기)으로 모아서 붙인다. 예매마다 조회하지 않는다 (N+1 방지) */
    private List<ReservationResponse> toResponses(List<Reservation> reservations) {
        if (reservations.isEmpty()) {
            return List.of();
        }
        List<Long> reservationIds = reservations.stream().map(Reservation::getId).toList();
        Map<Long, List<ReservationSeat>> seatsByReservation = reservationSeatRepository
                .findByReservationIdIn(reservationIds).stream()
                .collect(Collectors.groupingBy(ReservationSeat::getReservationId));

        List<Long> seatIds = seatsByReservation.values().stream()
                .flatMap(List::stream).map(ReservationSeat::getSeatId).distinct().toList();
        Map<Long, SeatInfo> seatInfoById = seatService.getSeatInfos(seatIds).stream()
                .collect(Collectors.toMap(SeatInfo::id, Function.identity()));
        Map<Long, String> titleByMatch = matchService.findTitles(
                reservations.stream().map(Reservation::getMatchId).distinct().toList());

        return reservations.stream()
                .map(reservation -> ReservationResponse.of(reservation, titleByMatch.get(reservation.getMatchId()),
                        seatsByReservation.getOrDefault(reservation.getId(), List.of()).stream()
                                .map(rs -> {
                                    SeatInfo info = seatInfoById.get(rs.getSeatId());
                                    return new ReservedSeatResponse(rs.getSeatId(), info.seatRow(),
                                            info.seatNumber(), rs.getPrice());
                                })
                                .toList()))
                .toList();
    }
}
