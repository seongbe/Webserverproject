package com.seongbe.ticketing.seat.service;

import com.seongbe.ticketing.global.exception.BusinessException;
import com.seongbe.ticketing.global.exception.ErrorCode;
import com.seongbe.ticketing.match.service.MatchService;
import com.seongbe.ticketing.seat.domain.SeatStatus;
import com.seongbe.ticketing.seat.dto.SeatInfo;
import com.seongbe.ticketing.seat.dto.SeatListResponse;
import com.seongbe.ticketing.seat.dto.SeatResponse;
import com.seongbe.ticketing.seat.repository.SeatRepository;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SeatServiceImpl implements SeatService {

    private final SeatRepository seatRepository;
    private final MatchService matchService;

    @Override
    public SeatListResponse getSeats(Long matchId) {
        matchService.validateExists(matchId);

        List<SeatResponse> seats = seatRepository.findByMatchIdOrderBySeatRowAscSeatNumberAsc(matchId).stream()
                .map(SeatResponse::from)
                .toList();
        long available = seats.stream().filter(seat -> seat.status() == SeatStatus.AVAILABLE).count();
        return new SeatListResponse(matchId, seats.size(), available, seats);
    }

    @Override
    public List<SeatInfo> getSeatsInMatch(Long matchId, Collection<Long> seatIds) {
        List<SeatInfo> seats = seatRepository.findByMatchIdAndIdIn(matchId, seatIds).stream()
                .map(SeatInfo::from)
                .toList();
        if (seats.size() != seatIds.size()) {
            throw new BusinessException(ErrorCode.SEAT_NOT_FOUND);
        }
        return seats;
    }

    @Override
    public List<SeatInfo> getSeatInfos(Collection<Long> seatIds) {
        if (seatIds.isEmpty()) {
            return List.of();
        }
        return seatRepository.findByIdIn(seatIds).stream().map(SeatInfo::from).toList();
    }

    @Override
    @Transactional
    public void sell(Long matchId, List<Long> sortedSeatIds, Long reservationId) {
        int updated = seatRepository.sellIfAvailable(matchId, sortedSeatIds, reservationId);
        if (updated != sortedSeatIds.size()) {
            // 일부만 바뀌었어도 호출한 트랜잭션 전체가 롤백되므로 좌석이 반쯤 팔린 상태는 남지 않는다
            throw new BusinessException(ErrorCode.SEAT_ALREADY_RESERVED);
        }
    }

    @Override
    @Transactional
    public int release(Long reservationId) {
        return seatRepository.releaseByReservationId(reservationId);
    }
}
