
package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.CommentaryResponse;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.repository.BallCommentaryRepository;
import com.krikbuzz.backend.repository.MatchRepository;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class CommentaryController {

    private final MatchRepository matchRepository;
    private final BallCommentaryRepository commentaryRepository;

    public CommentaryController(
            MatchRepository matchRepository,
            BallCommentaryRepository commentaryRepository) {
        this.matchRepository = matchRepository;
        this.commentaryRepository = commentaryRepository;
    }

    @GetMapping("/{matchId}/commentary")
    public List<CommentaryResponse> getCommentary(
            @PathVariable Long matchId) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Match not found"));

        return commentaryRepository
                .findTop50ByBall_Match_IdOrderByBall_SeqDesc(match.getId())
                .stream()
                .map(CommentaryResponse::from)
                .toList();
    }
}
