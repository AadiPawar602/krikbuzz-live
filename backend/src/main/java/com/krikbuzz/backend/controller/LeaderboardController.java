package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.LeaderboardResponse;
import com.krikbuzz.backend.service.LeaderboardService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{matchCode}/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping
    public List<LeaderboardResponse> getLeaderboard(
            @PathVariable String matchCode) {
        return leaderboardService.getLeaderboard(matchCode);
    }
}