
package com.krikbuzz.backend.service;

import com.krikbuzz.backend.entity.Ball;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.MatchStatus;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;

import java.util.concurrent.ThreadLocalRandom;

@Service
public class CricketSimulatorService {

    private static final int MAX_OVERS = 20;
    private static final int MAX_WICKETS = 10;

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final ApplicationEventPublisher eventPublisher;

    public CricketSimulatorService(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            ApplicationEventPublisher eventPublisher) {

        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.eventPublisher = eventPublisher;
    }

    // Fixed-rate scheduling avoids adding the full processing
    // duration to the configured interval.
    @Scheduled(fixedRateString = "${app.simulator.interval-ms:2500}", initialDelay = 3000)
    @Transactional
    public void generateDelivery() {

        Match match = matchRepository
                .findByMatchCodeForUpdate("demo")
                .orElse(null);

        if (match == null || match.getStatus() != MatchStatus.LIVE) {
            return;
        }

        generateDeliveryForMatch(match);
    }

    // Manual simulation: called by the admin API.
    @Transactional
    public Ball simulateDelivery(Long matchId) {

        Match match = matchRepository
                .findByIdForUpdate(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Match not found"));

        return generateDeliveryForMatch(match);
    }

    // Shared logic for automatic and manual simulation.
    private Ball generateDeliveryForMatch(Match match) {

        if (match.getStatus() != MatchStatus.LIVE) {
            throw new IllegalArgumentException(
                    "Cannot simulate a delivery for a match that is not live");
        }

        Long matchId = match.getId();
        Integer innings = match.getCurrentInnings();
        Integer cycleNumber = match.getCurrentCycle();

        long legalBalls = ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndLegalDeliveryTrue(
                        matchId, cycleNumber, innings);

        long wickets = ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndWicketTrue(
                        matchId, cycleNumber, innings);

        // Advance to the next innings or cycle when completed.
        if (legalBalls >= MAX_OVERS * 6 || wickets >= MAX_WICKETS) {

            if (innings == 1) {

                match.setCurrentInnings(2);

                System.out.println(
                        "First innings completed. Starting second innings.");

            } else {

                match.setCurrentInnings(1);
                match.setCurrentCycle(cycleNumber + 1);

                System.out.println(
                        "Match cycle completed. Starting cycle "
                                + (cycleNumber + 1));
            }

            matchRepository.save(match);

            // Refresh the local innings and cycle values.
            innings = match.getCurrentInnings();
            cycleNumber = match.getCurrentCycle();

            // The new innings starts with zero legal balls and wickets.
            legalBalls = 0;
            wickets = 0;

            // Continue immediately to generate the first delivery.
            // Do not return null or skip a simulation execution.
        }

        // Global sequence: never reset between innings or cycles.
        long seq = ballRepository
                .findTopByMatch_IdOrderBySeqDesc(matchId)
                .map(ball -> ball.getSeq() + 1)
                .orElse(1L);

        int overNumber = (int) (legalBalls / 6) + 1;
        int ballNumber = (int) (legalBalls % 6) + 1;

        ThreadLocalRandom random = ThreadLocalRandom.current();

        int batterRuns = 0;
        int extraRuns = 0;
        boolean legalDelivery = true;
        boolean wicket = false;
        String wicketType = null;

        int outcome = random.nextInt(100);

        if (outcome < 5) {

            // Wide: one extra run, not a legal delivery.
            extraRuns = 1;
            legalDelivery = false;

        } else if (outcome < 10 && wickets < MAX_WICKETS) {

            wicket = true;
            wicketType = "BOWLED";

        } else {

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

        Ball ball = new Ball();

        ball.setMatch(match);
        ball.setSeq(seq);
        ball.setCycleNumber(cycleNumber);
        ball.setInnings(innings);
        ball.setOverNumber(overNumber);
        ball.setBallNumber(ballNumber);

        String battingTeam = innings == 1
                ? match.getTeam1()
                : match.getTeam2();

        String batterName = battingTeam + " Batter " + (wickets + 1);

        ball.setBatterName(batterName);
        ball.setBatterRuns(batterRuns);
        ball.setExtraRuns(extraRuns);
        ball.setTotalRuns(totalRuns);
        ball.setWicket(wicket);
        ball.setLegalDelivery(legalDelivery);
        ball.setWicketType(wicketType);

        Ball savedBall = ballRepository.save(ball);

        eventPublisher.publishEvent(new BallSavedEvent(savedBall));

        System.out.println(
                "Ball saved | Cycle: " + cycleNumber
                        + " | Innings: " + innings
                        + " | Seq: " + seq
                        + " | Over: " + overNumber
                        + " | Ball: " + ballNumber
                        + " | Runs: " + totalRuns
                        + " | Wicket: " + wicket);

        return savedBall;
    }
}
