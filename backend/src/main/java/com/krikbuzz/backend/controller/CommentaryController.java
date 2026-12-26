package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.CommentaryResponse;
import com.krikbuzz.backend.repository.BallCommentaryRepository;
import com.krikbuzz.backend.service.MatchResolverService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class CommentaryController {

    private final MatchResolverService matchResolverService;
    private final BallCommentaryRepository commentaryRepository;

    public CommentaryController(
            MatchResolverService matchResolverService,
            BallCommentaryRepository commentaryRepository) {

        this.matchResolverService = matchResolverService;
        this.commentaryRepository = commentaryRepository;
    }

    @GetMapping("/{matchId}/commentary")
    public List<CommentaryResponse> getCommentary(
            @PathVariable String matchId) {

        Long resolvedMatchId = matchResolverService.resolveId(matchId);

        return commentaryRepository
                .findTop50ByBall_Match_IdOrderByBall_SeqDesc(resolvedMatchId)
                .stream()
                .map(CommentaryResponse::from)
                .toList();
    }
}