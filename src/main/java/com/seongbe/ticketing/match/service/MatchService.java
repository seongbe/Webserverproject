package com.seongbe.ticketing.match.service;

import com.seongbe.ticketing.match.dto.MatchResponse;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface MatchService {

    List<MatchResponse> findAll();

    MatchResponse getMatch(Long matchId);

    /** 경기가 없으면 MATCH_NOT_FOUND. 다른 도메인(좌석, 예매)에서 존재 확인용으로 쓴다 */
    void validateExists(Long matchId);

    /** 경기가 없으면 MATCH_NOT_FOUND, 예매 기간(OPEN)이 아니면 MATCH_NOT_OPEN */
    void validateOpen(Long matchId);

    /** 경기 id → 제목. 예매 내역 표시용으로 여러 경기를 쿼리 한 번에 조회한다 */
    Map<Long, String> findTitles(Collection<Long> matchIds);
}
