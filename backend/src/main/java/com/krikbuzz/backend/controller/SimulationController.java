
package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.entity.Ball;
import com.krikbuzz.backend.service.CricketSimulatorService;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class SimulationController {

    private final CricketSimulatorService cricketSimulatorService;

    public SimulationController(
            CricketSimulatorService cricketSimulatorService) {
        this.cricketSimulatorService = cricketSimulatorService;
    }

    @PostMapping("/{matchId}/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Object> simulateDelivery(
            @PathVariable Long matchId) {

        Ball ball = cricketSimulatorService.simulateDelivery(matchId);

        if (ball == null) {
            return Map.of(
                    "message", "Innings completed. Match advanced to the next innings.");
        }

        return Map.of(
                "message", "Delivery simulated successfully",
                "ball", BallResponse.from(ball));
    }
}
