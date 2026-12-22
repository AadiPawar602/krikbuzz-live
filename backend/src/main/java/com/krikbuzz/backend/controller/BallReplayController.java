
package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;

import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.simp.annotation.SubscribeMapping;
import org.springframework.stereotype.Controller;

import java.util.List;

@Controller
public class BallReplayController {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;

    public BallReplayController(
            MatchRepository matchRepository,
            BallRepository ballRepository) {

        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
    }

    @SubscribeMapping("/matches/{matchCode}/replay")
    public List<BallResponse> replayMissedBalls(
            @DestinationVariable String matchCode,
            @Header(name = "since", required = false) Long since) {

        Match match = matchRepository.findByMatchCode(matchCode)
                .orElseThrow(() -> new RuntimeException("Match not found"));

        Long lastReceivedSeq = since == null ? 0L : since;

        return ballRepository
                .findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
                        match.getId(),
                        lastReceivedSeq)
                .stream()
                .map(BallResponse::from)
                .toList();
    }
}
