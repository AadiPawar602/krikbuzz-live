package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.BallsResponse;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.service.MatchResolverService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class BallController {

        private final MatchResolverService matchResolverService;
        private final BallRepository ballRepository;

        public BallController(
                        MatchResolverService matchResolverService,
                        BallRepository ballRepository) {

                this.matchResolverService = matchResolverService;
                this.ballRepository = ballRepository;
        }

        // Get every ball after the supplied sequence number.
        // Supports both public match codes and numeric database IDs.
        @GetMapping("/{matchId}/balls")
        public BallsResponse getBalls(
                        @PathVariable String matchId,
                        @RequestParam(defaultValue = "0") Long since) {

                Long resolvedMatchId = matchResolverService.resolveId(matchId);

                List<BallResponse> balls = ballRepository
                                .findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
                                                resolvedMatchId, since)
                                .stream()
                                .map(BallResponse::from)
                                .toList();

                return new BallsResponse(balls);
        }

        // Get the latest 12 deliveries.
        @GetMapping("/{matchId}/balls/recent")
        public List<BallResponse> getRecentBalls(
                        @PathVariable String matchId) {

                Long resolvedMatchId = matchResolverService.resolveId(matchId);

                return ballRepository
                                .findTop12ByMatch_IdOrderBySeqDesc(resolvedMatchId)
                                .stream()
                                .map(BallResponse::from)
                                .toList();
        }
}