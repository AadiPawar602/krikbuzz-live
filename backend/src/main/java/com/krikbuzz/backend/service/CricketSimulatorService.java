
package com.krikbuzz.backend.service;

import com.krikbuzz.backend.entity.Ball;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.MatchStatus;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.ThreadLocalRandom;

@Service
public class CricketSimulatorService {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;

    public CricketSimulatorService(
            MatchRepository matchRepository,
            BallRepository ballRepository) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
    }

    @Scheduled(fixedDelay = 3000, initialDelay = 3000)
    @Transactional
    public void generateDelivery() {

        Match match = matchRepository
                .findByMatchCode("demo")
                .orElse(null);

        if (match == null || match.getStatus() != MatchStatus.LIVE) {
            return;
        }

        Long matchId = match.getId();
        Integer innings = match.getCurrentInnings();

        // Get the next sequence number.
        long seq = ballRepository
                .findTopByMatch_IdOrderBySeqDesc(matchId)
                .map(ball -> ball.getSeq() + 1)
                .orElse(1L);

        // Count legal deliveries in the current innings.
        long legalBalls = ballRepository
                .countByMatch_IdAndInningsAndLegalDeliveryTrue(
                        matchId, innings);

        // Count wickets in the current innings.
        long wickets = ballRepository
                .countByMatch_IdAndInningsAndWicketTrue(
                        matchId, innings);

        int overNumber = (int) (legalBalls / 6) + 1;
        int ballNumber = (int) (legalBalls % 6) + 1;

        ThreadLocalRandom random = ThreadLocalRandom.current();

        int batterRuns = 0;
        int extraRuns = 0;
        boolean legalDelivery = true;
        boolean wicket = false;
        String wicketType = null;

        int outcome = random.nextInt(100);

        // Wide or no-ball: does not count as a legal delivery.
        if (outcome < 5) {

            extraRuns = 1;
            legalDelivery = false;

        } else if (outcome < 10 && wickets < 10) {

            // Wicket.
            wicket = true;
            wicketType = "BOWLED";

        } else {

            // Normal delivery.
            int runs = random.nextInt(100);

            if (runs < 30) {
                batterRuns = 0;
            } else if (runs < 65) {
                batterRuns = 1;
            } else if (runs < 78) {
                batterRuns = 2;
            } else if (runs < 82) {
                batterRuns = 3;
            } else if (runs < 94) {
                batterRuns = 4;
            } else {
                batterRuns = 6;
            }
        }

        int totalRuns = batterRuns + extraRuns;

        // Create the delivery record.
        Ball ball = new Ball();

        ball.setMatch(match);
        ball.setSeq(seq);
        ball.setInnings(innings);
        ball.setOverNumber(overNumber);
        ball.setBallNumber(ballNumber);
        ball.setBatterRuns(batterRuns);
        ball.setExtraRuns(extraRuns);
        ball.setTotalRuns(totalRuns);
        ball.setWicket(wicket);
        ball.setLegalDelivery(legalDelivery);
        ball.setWicketType(wicketType);

        // Persist delivery in MySQL.
        ballRepository.save(ball);

        System.out.println(
                "Ball saved | Match: demo"
                        + " | Seq: " + seq
                        + " | Over: " + overNumber
                        + " | Ball: " + ballNumber
                        + " | Runs: " + totalRuns
                        + " | Wicket: " + wicket);
    }
}
