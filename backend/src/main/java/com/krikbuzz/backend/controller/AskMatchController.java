package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.AskRequest;
import com.krikbuzz.backend.dto.AskResponse;
import com.krikbuzz.backend.service.AskMatchService;
import com.krikbuzz.backend.service.MatchResolverService;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{matchId}/ask")
public class AskMatchController {

    private final AskMatchService askMatchService;
    private final MatchResolverService matchResolverService;

    public AskMatchController(
            AskMatchService askMatchService,
            MatchResolverService matchResolverService) {

        this.askMatchService = askMatchService;
        this.matchResolverService = matchResolverService;
    }

    @PreAuthorize("hasRole('FAN')")
    @PostMapping
    public AskResponse askQuestion(
            @PathVariable String matchId,
            @Valid @RequestBody AskRequest request) {

        Long resolvedMatchId = matchResolverService.resolveId(matchId);

        String answer = askMatchService.answer(
                resolvedMatchId,
                request.question());

        return new AskResponse(answer);
    }
}