package com.seongbe.ticketing.match.controller;

import com.seongbe.ticketing.match.dto.MatchResponse;
import com.seongbe.ticketing.match.service.MatchService;
import java.util.List;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "경기")
@RestController
@RequestMapping("/api/matches")
@RequiredArgsConstructor
public class MatchController {

    private final MatchService matchService;

    @Operation(summary = "경기 목록")
    @GetMapping
    public List<MatchResponse> findAll() {
        return matchService.findAll();
    }

    @Operation(summary = "경기 상세")
    @GetMapping("/{matchId}")
    public MatchResponse getMatch(@PathVariable Long matchId) {
        return matchService.getMatch(matchId);
    }
}
