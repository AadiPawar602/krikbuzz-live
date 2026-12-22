package com.krikbuzz.backend.dto;

public record LeaderboardResponse(
        Long userId,
        String name,
        Integer totalPoints,
        Integer correctPredictions,
        Integer totalPredictions,
        Integer rank) {
}