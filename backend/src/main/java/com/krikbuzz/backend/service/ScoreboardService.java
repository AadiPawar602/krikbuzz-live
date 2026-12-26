
package com.krikbuzz.backend.service;

import com.krikbuzz.backend.entity.Ball;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.MatchStatus;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class ScoreboardService {

        private final MatchRepository matchRepository;
        private final BallRepository ballRepository;

        public ScoreboardService(
                        MatchRepository matchRepository,
                        BallRepository ballRepository) {

                this.matchRepository = matchRepository;
                this.ballRepository = ballRepository;
        }

        @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
        public Map<String, Object> getScoreboard(String matchCode) {

                Match match = matchRepository.findByMatchCode(matchCode)
                                .orElseThrow(() -> new RuntimeException("Match not found"));

                Long matchId = match.getId();
                Integer innings = match.getCurrentInnings();
                Integer cycleNumber = match.getCurrentCycle();

                long runs = ballRepository.getTotalRuns(
                                matchId, cycleNumber, innings);

                long wickets = ballRepository
                                .countByMatch_IdAndCycleNumberAndInningsAndWicketTrue(
                                                matchId, cycleNumber, innings);

                long legalBalls = ballRepository
                                .countByMatch_IdAndCycleNumberAndInningsAndLegalDeliveryTrue(
                                                matchId, cycleNumber, innings);

                long completedOvers = legalBalls / 6;
                long ballsInCurrentOver = legalBalls % 6;

                String overs = completedOvers + "." + ballsInCurrentOver;

                double runRate = legalBalls == 0
                                ? 0.0
                                : (runs * 6.0) / legalBalls;

                Long latestSeq = ballRepository
                                .findTopByMatch_IdOrderBySeqDesc(matchId)
                                .map(Ball::getSeq)
                                .orElse(0L);

                // Prediction eligibility
                boolean predictionsOpen = false;
                int eligiblePredictionOver = 0;

                boolean inningsActive = match.getStatus() == MatchStatus.LIVE
                                && wickets < 10
                                && legalBalls < 120;

                if (inningsActive) {

                        int currentOver = (int) (legalBalls / 6) + 1;

                        long deliveriesInCurrentOver = ballRepository
                                        .countByMatch_IdAndCycleNumberAndInningsAndOverNumber(
                                                        matchId,
                                                        cycleNumber,
                                                        innings,
                                                        currentOver);

                        int candidateOver = deliveriesInCurrentOver > 0
                                        ? currentOver + 1
                                        : currentOver;

                        if (candidateOver <= 20) {
                                predictionsOpen = true;
                                eligiblePredictionOver = candidateOver;
                        }
                }

                return Map.ofEntries(
                                Map.entry("matchCode", match.getMatchCode()),
                                Map.entry("matchName", match.getName()),
                                Map.entry("team1", match.getTeam1()),
                                Map.entry("team2", match.getTeam2()),
                                Map.entry("status", match.getStatus()),
                                Map.entry("innings", innings),
                                Map.entry("currentCycle", cycleNumber),
                                Map.entry("runs", runs),
                                Map.entry("wickets", wickets),
                                Map.entry("overs", overs),
                                Map.entry("legalBalls", legalBalls),
                                Map.entry("runRate",
                                                Math.round(runRate * 100.0) / 100.0),
                                Map.entry("latestSeq", latestSeq),
                                Map.entry("predictionsOpen", predictionsOpen),
                                Map.entry("eligiblePredictionOver",
                                                eligiblePredictionOver));
        }
}
