package com.seongbe.ticketing.seat.service;

import com.seongbe.ticketing.seat.dto.SeatInfo;
import com.seongbe.ticketing.seat.dto.SeatListResponse;
import java.util.Collection;
import java.util.List;

public interface SeatService {

    SeatListResponse getSeats(Long matchId);

    /** 요청한 좌석이 모두 이 경기의 좌석인지 확인하고 정보를 돌려준다. 하나라도 없으면 SEAT_NOT_FOUND */
    List<SeatInfo> getSeatsInMatch(Long matchId, Collection<Long> seatIds);

    /** 좌석 정보 조회 (예매 내역 표시용). 상태와 무관 */
    List<SeatInfo> getSeatInfos(Collection<Long> seatIds);

    /** 조건부 UPDATE로 좌석을 판매한다. 하나라도 이미 팔렸으면 SEAT_ALREADY_RESERVED */
    void sell(Long matchId, List<Long> sortedSeatIds, Long reservationId);

    /** 예매가 점유한 좌석을 되돌린다. 반환값 = 되돌린 좌석 수 */
    int release(Long reservationId);
}
