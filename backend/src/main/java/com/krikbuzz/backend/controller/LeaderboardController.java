package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.LeaderboardResponse;
import com.krikbuzz.backend.service.LeaderboardService;
import com.krikbuzz.backend.service.MatchResolverService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{matchId}/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;
    private final MatchResolverService matchResolverService;

    public LeaderboardController(
            LeaderboardService leaderboardService,
            MatchResolverService matchResolverService) {

        this.leaderboardService = leaderboardService;
        this.matchResolverService = matchResolverService;
    }

    @GetMapping
    public List<LeaderboardResponse> getLeaderboard(
            @PathVariable String matchId) {

        Long resolvedMatchId = matchResolverService.resolveId(matchId);

        return leaderboardService.getLeaderboard(resolvedMatchId);
    }
}