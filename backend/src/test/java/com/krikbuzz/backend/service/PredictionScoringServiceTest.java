
package com.krikbuzz.backend.service;

import com.krikbuzz.backend.entity.Ball;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.Prediction;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.PredictionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class PredictionScoringServiceTest {

    private BallRepository ballRepository;
    private PredictionRepository predictionRepository;
    private PredictionScoringService scoringService;

    private Ball ball;

    @BeforeEach
    void setUp() {
        ballRepository = mock(BallRepository.class);
        predictionRepository = mock(PredictionRepository.class);

        scoringService = new PredictionScoringService(
                ballRepository,
                predictionRepository);

        Match match = mock(Match.class);
        when(match.getId()).thenReturn(1L);

        ball = new Ball();
        ball.setMatch(match);
        ball.setCycleNumber(1);
        ball.setInnings(1);
        ball.setOverNumber(1);
    }

    private Prediction prediction(String bucket) {
        Prediction prediction = new Prediction();
        prediction.setBucket(bucket);
        prediction.setPoints(0);
        return prediction;
    }

    private void prepareCompletedOver(long totalRuns, List<Prediction> predictions) {
        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndOverNumberAndLegalDeliveryTrue(
                        1L, 1, 1, 1))
                .thenReturn(6L);

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndLegalDeliveryTrue(
                        1L, 1, 1))
                .thenReturn(6L);

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndWicketTrue(
                        1L, 1, 1))
                .thenReturn(0L);

        when(predictionRepository
                .findByMatch_IdAndCycleNumberAndInningsAndOverNumber(
                        1L, 1, 1, 1))
                .thenReturn(predictions);

        when(ballRepository.getOverRuns(1L, 1, 1, 1))
                .thenReturn(totalRuns);
    }

    @Test
    void exactPredictionShouldAward10Points() {
        Prediction prediction = prediction("6-10");
        prepareCompletedOver(8, List.of(prediction));

        scoringService.scoreCompletedOver(ball);

        assertEquals(10, prediction.getPoints());
        verify(predictionRepository).saveAll(List.of(prediction));
    }

    @Test
    void adjacentPredictionShouldAward3Points() {
        Prediction prediction = prediction("0-5");
        prepareCompletedOver(8, List.of(prediction));

        scoringService.scoreCompletedOver(ball);

        assertEquals(3, prediction.getPoints());
    }

    @Test
    void distantPredictionShouldAward0Points() {
        Prediction prediction = prediction("0-5");
        prepareCompletedOver(15, List.of(prediction));

        scoringService.scoreCompletedOver(ball);

        assertEquals(0, prediction.getPoints());
    }

    @Test
    void unfinishedOverShouldNotBeScored() {
        Prediction prediction = prediction("6-10");

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndOverNumberAndLegalDeliveryTrue(
                        1L, 1, 1, 1))
                .thenReturn(3L);

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndLegalDeliveryTrue(
                        1L, 1, 1))
                .thenReturn(3L);

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndWicketTrue(
                        1L, 1, 1))
                .thenReturn(0L);

        scoringService.scoreCompletedOver(ball);

        verify(predictionRepository, never())
                .findByMatch_IdAndCycleNumberAndInningsAndOverNumber(
                        anyLong(), anyInt(), anyInt(), anyInt());

        verify(predictionRepository, never()).saveAll(anyList());
    }

    @Test
    void partialOverShouldBeScoredWhenInningsEnds() {
        Prediction prediction = prediction("6-10");

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndOverNumberAndLegalDeliveryTrue(
                        1L, 1, 1, 1))
                .thenReturn(3L);

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndLegalDeliveryTrue(
                        1L, 1, 1))
                .thenReturn(75L);

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndWicketTrue(
                        1L, 1, 1))
                .thenReturn(10L);

        when(predictionRepository
                .findByMatch_IdAndCycleNumberAndInningsAndOverNumber(
                        1L, 1, 1, 1))
                .thenReturn(List.of(prediction));

        when(ballRepository.getOverRuns(1L, 1, 1, 1))
                .thenReturn(8L);

        scoringService.scoreCompletedOver(ball);

        assertEquals(10, prediction.getPoints());
        verify(predictionRepository).saveAll(List.of(prediction));
    }
}
