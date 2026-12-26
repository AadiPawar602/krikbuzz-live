package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.entity.Ball;
import com.krikbuzz.backend.service.CricketSimulatorService;
import com.krikbuzz.backend.service.MatchResolverService;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class SimulationController {

    private final CricketSimulatorService cricketSimulatorService;
    private final MatchResolverService matchResolverService;

    public SimulationController(
            CricketSimulatorService cricketSimulatorService,
            MatchResolverService matchResolverService) {

        this.cricketSimulatorService = cricketSimulatorService;
        this.matchResolverService = matchResolverService;
    }

    @PostMapping("/{matchId}/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> simulateDelivery(
            @PathVariable String matchId) {

        Long resolvedMatchId = matchResolverService.resolveId(matchId);

        Ball ball = cricketSimulatorService
                .simulateDelivery(resolvedMatchId);

        if (ball == null) {
            return Map.of(
                    "message",
                    "Innings completed. Match advanced to the next innings.");
        }

        return Map.of(
                "message", "Delivery simulated successfully",
                "ball", BallResponse.from(ball));
    }
}