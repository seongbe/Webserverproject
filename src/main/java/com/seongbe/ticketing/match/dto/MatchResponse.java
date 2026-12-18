package com.seongbe.ticketing.match.dto;

import com.seongbe.ticketing.match.domain.Match;
import com.seongbe.ticketing.match.domain.MatchStatus;
import java.time.LocalDateTime;

public record MatchResponse(Long id, String title, String venue, LocalDateTime startsAt,
                            MatchStatus status, long availableSeats) {

    public static MatchResponse of(Match match, long availableSeats) {
        return new MatchResponse(match.getId(), match.getTitle(), match.getVenue(),
                match.getStartsAt(), match.getStatus(), availableSeats);
    }
}
