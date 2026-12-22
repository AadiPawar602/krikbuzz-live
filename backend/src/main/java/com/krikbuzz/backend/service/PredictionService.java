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
            String matchCode,
            PredictionRequest request,
            String email) {

        Match match = matchRepository.findByMatchCode(matchCode)
                .orElseThrow(() -> new IllegalArgumentException("Match not found"));

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (match.getStatus() != com.krikbuzz.backend.entity.MatchStatus.LIVE) {
            throw new IllegalArgumentException("Predictions are only allowed for live matches");
        }

        Integer cycleNumber = match.getCurrentCycle();
        Integer innings = request.innings();
        Integer overNumber = request.over();

        if (!innings.equals(match.getCurrentInnings())) {
            throw new IllegalArgumentException(
                    "Predictions are only allowed for the current innings");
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