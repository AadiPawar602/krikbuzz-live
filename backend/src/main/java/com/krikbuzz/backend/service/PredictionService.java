package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.PredictionRequest;
import com.krikbuzz.backend.dto.PredictionResponse;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.Prediction;
import com.krikbuzz.backend.entity.User;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.PredictionRepository;
import com.krikbuzz.backend.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PredictionService {

        private final PredictionRepository predictionRepository;
        private final MatchRepository matchRepository;
        private final UserRepository userRepository;
        private final BallRepository ballRepository;

        public PredictionService(
                        PredictionRepository predictionRepository,
                        MatchRepository matchRepository,
                        UserRepository userRepository,
                        BallRepository ballRepository) {
                this.predictionRepository = predictionRepository;
                this.matchRepository = matchRepository;
                this.userRepository = userRepository;
                this.ballRepository = ballRepository;
        }

        @Transactional
        public PredictionResponse submitPrediction(
                        Long matchId,
                        PredictionRequest request,
                        String email) {

                // Lock the match row until this prediction transaction completes.
                Match match = matchRepository.findByIdForUpdate(matchId)
                                .orElseThrow(() -> new IllegalArgumentException("Match not found"));

                User user = userRepository.findByEmail(email)
                                .orElseThrow(() -> new IllegalArgumentException("User not found"));

                if (match.getStatus() != com.krikbuzz.backend.entity.MatchStatus.LIVE) {
                        throw new IllegalArgumentException("Predictions are only allowed for live matches");
                }

                Integer cycleNumber = match.getCurrentCycle();
                // Check whether the current innings has already finished.
                long totalInningsWickets = ballRepository
                                .countByMatch_IdAndCycleNumberAndInningsAndWicketTrue(
                                                match.getId(),
                                                cycleNumber,
                                                match.getCurrentInnings());

                long totalInningsLegalBalls = ballRepository
                                .countByMatch_IdAndCycleNumberAndInningsAndLegalDeliveryTrue(
                                                match.getId(),
                                                cycleNumber,
                                                match.getCurrentInnings());

                if (totalInningsWickets >= 10 || totalInningsLegalBalls >= 120) {
                        throw new IllegalArgumentException(
                                        "Predictions are closed because the innings has finished");
                }

                Integer innings = request.innings();
                Integer overNumber = request.over();

                if (!innings.equals(match.getCurrentInnings())) {
                        throw new IllegalArgumentException(
                                        "Predictions are only allowed for the current innings");
                }

                // Count legal deliveries in the current innings and cycle.
                long legalBalls = ballRepository
                                .countByMatch_IdAndCycleNumberAndInningsAndLegalDeliveryTrue(
                                                match.getId(),
                                                cycleNumber,
                                                innings);

                // Identify the over currently in progress (or about to start).
                int currentOver = (int) (legalBalls / 6) + 1;

                if (currentOver > 20) {
                        throw new IllegalArgumentException(
                                        "There are no more overs available for predictions");
                }

                // Check whether any delivery has started in this over.
                long deliveriesInCurrentOver = ballRepository
                                .countByMatch_IdAndCycleNumberAndInningsAndOverNumber(
                                                match.getId(),
                                                cycleNumber,
                                                innings,
                                                currentOver);

                // If the current over has started, target the next over.
                int eligibleOver = deliveriesInCurrentOver > 0
                                ? currentOver + 1
                                : currentOver;

                if (eligibleOver > 20 || !overNumber.equals(eligibleOver)) {
                        throw new IllegalArgumentException(
                                        "Predictions are only allowed for the upcoming over: "
                                                        + eligibleOver);
                }

                if (predictionRepository
                                .existsByMatch_IdAndUser_IdAndCycleNumberAndInningsAndOverNumber(
                                                match.getId(),
                                                user.getId(),
                                                cycleNumber,
                                                innings,
                                                overNumber)) {
                        throw new IllegalArgumentException(
                                        "You have already predicted for this over");
                }

                long deliveriesStarted = ballRepository
                                .countByMatch_IdAndCycleNumberAndInningsAndOverNumber(
                                                match.getId(),
                                                cycleNumber,
                                                innings,
                                                overNumber);

                if (deliveriesStarted > 0) {
                        throw new IllegalArgumentException(
                                        "Predictions are locked because this over has started");
                }

                Prediction prediction = new Prediction();
                prediction.setMatch(match);
                prediction.setUser(user);
                prediction.setCycleNumber(cycleNumber);
                prediction.setInnings(innings);
                prediction.setOverNumber(overNumber);
                prediction.setBucket(request.bucket());
                prediction.setPoints(0);

                Prediction saved = predictionRepository.save(prediction);

                return PredictionResponse.from(saved);
        }
}