package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.LeaderboardResponse;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.Prediction;
import com.krikbuzz.backend.entity.User;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.PredictionRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class LeaderboardService {

        private final MatchRepository matchRepository;
        private final PredictionRepository predictionRepository;

        public LeaderboardService(
                        MatchRepository matchRepository,
                        PredictionRepository predictionRepository) {
                this.matchRepository = matchRepository;
                this.predictionRepository = predictionRepository;
        }

        @Transactional(readOnly = true)
        public List<LeaderboardResponse> getLeaderboard(Long matchId) {

                Match match = matchRepository.findById(matchId)
                                .orElseThrow(() -> new IllegalArgumentException("Match not found"));

                List<Prediction> predictions = predictionRepository.findByMatch_Id(match.getId());

                Map<Long, List<Prediction>> predictionsByUser = new HashMap<>();

                for (Prediction prediction : predictions) {
                        Long userId = prediction.getUser().getId();

                        predictionsByUser
                                        .computeIfAbsent(userId, key -> new java.util.ArrayList<>())
                                        .add(prediction);
                }

                List<LeaderboardResponse> leaderboard = predictionsByUser.values()
                                .stream()
                                .map(userPredictions -> {

                                        User user = userPredictions.get(0).getUser();

                                        int totalPoints = userPredictions.stream()
                                                        .mapToInt(Prediction::getPoints)
                                                        .sum();

                                        int correctPredictions = (int) userPredictions.stream()
                                                        .filter(prediction -> prediction.getPoints() == 10)
                                                        .count();

                                        return new LeaderboardResponse(
                                                        user.getId(),
                                                        user.getName(),
                                                        totalPoints,
                                                        correctPredictions,
                                                        userPredictions.size(),
                                                        0);
                                })
                                .sorted(
                                                Comparator.comparingInt(
                                                                LeaderboardResponse::totalPoints).reversed()
                                                                .thenComparing(
                                                                                Comparator.comparingInt(
                                                                                                LeaderboardResponse::correctPredictions)
                                                                                                .reversed()))
                                .toList();

                java.util.concurrent.atomic.AtomicInteger rank = new java.util.concurrent.atomic.AtomicInteger(1);

                return leaderboard.stream()
                                .map(entry -> new LeaderboardResponse(
                                                entry.userId(),
                                                entry.name(),
                                                entry.totalPoints(),
                                                entry.correctPredictions(),
                                                entry.totalPredictions(),
                                                rank.getAndIncrement()))
                                .toList();
        }
}