package com.krikbuzz.backend.service;

import com.krikbuzz.backend.entity.Ball;
import com.krikbuzz.backend.entity.Prediction;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.PredictionRepository;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PredictionScoringService {

    private final BallRepository ballRepository;
    private final PredictionRepository predictionRepository;

    public PredictionScoringService(
            BallRepository ballRepository,
            PredictionRepository predictionRepository) {
        this.ballRepository = ballRepository;
        this.predictionRepository = predictionRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void scoreCompletedOver(Ball ball) {
        if (!Boolean.TRUE.equals(ball.getLegalDelivery())) {
            return;
        }

        Long matchId = ball.getMatch().getId();
        Integer cycleNumber = ball.getCycleNumber();
        Integer innings = ball.getInnings();
        Integer overNumber = ball.getOverNumber();

        long legalBalls = ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndOverNumberAndLegalDeliveryTrue(
                        matchId,
                        cycleNumber,
                        innings,
                        overNumber);

        if (legalBalls < 6) {
            return;
        }

        List<Prediction> predictions = predictionRepository
                .findByMatch_IdAndCycleNumberAndInningsAndOverNumber(
                        matchId,
                        cycleNumber,
                        innings,
                        overNumber);

        if (predictions.isEmpty()) {
            return;
        }

        long totalRuns = ballRepository.getOverRuns(
                matchId,
                cycleNumber,
                innings,
                overNumber);

        String actualBucket = getBucket(totalRuns);

        for (Prediction prediction : predictions) {
            int points = calculatePoints(
                    prediction.getBucket(),
                    actualBucket);

            prediction.setPoints(points);
        }

        predictionRepository.saveAll(predictions);
    }

    private String getBucket(long runs) {
        if (runs <= 5) {
            return "0-5";
        }

        if (runs <= 10) {
            return "6-10";
        }

        return "11+";
    }

    private int calculatePoints(String predicted, String actual) {

        if (predicted.equals(actual)) {
            return 10;
        }

        int predictedRank = getRank(predicted);
        int actualRank = getRank(actual);

        if (Math.abs(predictedRank - actualRank) == 1) {
            return 3;
        }

        return 0;
    }

    private int getRank(String bucket) {
        return switch (bucket) {
            case "0-5" -> 0;
            case "6-10" -> 1;
            case "11+" -> 2;
            default -> -1;
        };
    }
}