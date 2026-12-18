package com.seongbe.ticketing.match.repository;

import com.seongbe.ticketing.match.domain.Match;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MatchRepository extends JpaRepository<Match, Long> {

    List<Match> findAllByOrderByStartsAtAsc();
}
