package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.AskRequest;
import com.krikbuzz.backend.dto.AskResponse;
import com.krikbuzz.backend.service.AskMatchService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{matchId}/ask")
public class AskMatchController {

    private final AskMatchService askMatchService;

    public AskMatchController(AskMatchService askMatchService) {
        this.askMatchService = askMatchService;
    }

    @PreAuthorize("hasRole('FAN')")
    @PostMapping
    public AskResponse askQuestion(
            @PathVariable Long matchId,
            @Valid @RequestBody AskRequest request) {

        String answer = askMatchService.answer(
                matchId,
                request.question());

        return new AskResponse(answer);
    }
}