package com.seongbe.ticketing.match.service;

import com.seongbe.ticketing.global.exception.BusinessException;
import com.seongbe.ticketing.global.exception.ErrorCode;
import com.seongbe.ticketing.match.domain.Match;
import com.seongbe.ticketing.match.dto.MatchResponse;
import com.seongbe.ticketing.match.repository.MatchRepository;
import com.seongbe.ticketing.seat.domain.SeatStatus;
import com.seongbe.ticketing.seat.dto.AvailableSeatCount;
import com.seongbe.ticketing.seat.repository.SeatRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MatchServiceImpl implements MatchService {

    private final MatchRepository matchRepository;
    // 예외: 잔여석 집계만 SeatRepository를 직접 쓴다.
    // SeatService는 MatchService를 부르므로, SeatService를 쓰면 서로를 참조하게 된다. (2026-12-18 결정)
    private final SeatRepository seatRepository;

    @Override
    public List<MatchResponse> findAll() {
        // 경기마다 COUNT 쿼리를 날리지 않도록 GROUP BY 한 번으로 집계한다
        Map<Long, Long> availableByMatch = seatRepository.countByStatusGroupByMatch(SeatStatus.AVAILABLE)
                .stream()
                .collect(Collectors.toMap(AvailableSeatCount::matchId, AvailableSeatCount::count));

        return matchRepository.findAllByOrderByStartsAtAsc().stream()
                .map(match -> MatchResponse.of(match, availableByMatch.getOrDefault(match.getId(), 0L)))
                .toList();
    }

    @Override
    public MatchResponse getMatch(Long matchId) {
        Match match = findMatch(matchId);
        return MatchResponse.of(match, seatRepository.countByMatchIdAndStatus(matchId, SeatStatus.AVAILABLE));
    }

    @Override
    public void validateExists(Long matchId) {
        if (!matchRepository.existsById(matchId)) {
            throw new BusinessException(ErrorCode.MATCH_NOT_FOUND);
        }
    }

    @Override
    public void validateOpen(Long matchId) {
        if (!findMatch(matchId).isOpen()) {
            throw new BusinessException(ErrorCode.MATCH_NOT_OPEN);
        }
    }

    @Override
    public Map<Long, String> findTitles(Collection<Long> matchIds) {
        if (matchIds.isEmpty()) {
            return Map.of();
        }
        return matchRepository.findAllById(matchIds).stream()
                .collect(Collectors.toMap(Match::getId, Match::getTitle));
    }

    private Match findMatch(Long matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MATCH_NOT_FOUND));
    }
}
