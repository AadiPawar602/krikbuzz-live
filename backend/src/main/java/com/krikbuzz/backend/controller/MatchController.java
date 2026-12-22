package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.service.ScoreboardService;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchRepository matchRepository;
    private final ScoreboardService scoreboardService;

    public MatchController(
            MatchRepository matchRepository,
            ScoreboardService scoreboardService) {

        this.matchRepository = matchRepository;
        this.scoreboardService = scoreboardService;
    }

    // Get all matches
    @GetMapping
    public List<Match> getAllMatches() {
        return matchRepository.findAll();
    }

    // Get live scoreboard
    @GetMapping("/{matchCode}/scoreboard")
    public Map<String, Object> getScoreboard(
            @PathVariable String matchCode) {

        return scoreboardService.getScoreboard(matchCode);
    }
}