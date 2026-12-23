package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.PredictionRequest;
import com.krikbuzz.backend.dto.PredictionResponse;
import com.krikbuzz.backend.service.PredictionService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{matchId}/predictions")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @PreAuthorize("hasRole('FAN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PredictionResponse submitPrediction(
            @PathVariable Long matchId,
            @Valid @RequestBody PredictionRequest request,
            Authentication authentication) {

        return predictionService.submitPrediction(
                matchId,
                request,
                authentication.getName());
    }
}