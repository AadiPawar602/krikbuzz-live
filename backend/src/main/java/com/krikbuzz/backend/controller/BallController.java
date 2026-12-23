
package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.BallsResponse;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class BallController {

        private final MatchRepository matchRepository;
        private final BallRepository ballRepository;

        public BallController(
                        MatchRepository matchRepository,
                        BallRepository ballRepository) {

                this.matchRepository = matchRepository;
                this.ballRepository = ballRepository;
        }

        @GetMapping("/{matchCode}/balls")
        public BallsResponse getBalls(
                        @PathVariable String matchCode,
                        @RequestParam(defaultValue = "0") Long since) {

                Match match = matchRepository.findByMatchCode(matchCode)
                                .orElseThrow(() -> new RuntimeException("Match not found"));

                List<BallResponse> balls = ballRepository
                                .findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
                                                match.getId(), since)
                                .stream()
                                .map(BallResponse::from)
                                .toList();

                return new BallsResponse(balls);
        }

        @GetMapping("/{matchCode}/balls/recent")
        public List<BallResponse> getRecentBalls(
                        @PathVariable String matchCode) {

                Match match = matchRepository.findByMatchCode(matchCode)
                                .orElseThrow(() -> new RuntimeException("Match not found"));

                return ballRepository
                                .findTop12ByMatch_IdOrderBySeqDesc(match.getId())
                                .stream()
                                .map(BallResponse::from)
                                .toList();
        }
}
