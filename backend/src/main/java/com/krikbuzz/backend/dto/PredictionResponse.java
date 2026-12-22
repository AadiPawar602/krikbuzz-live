
package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.entity.Prediction;

import java.time.LocalDateTime;

public record PredictionResponse(
        Long id,
        String matchCode,
        Integer cycleNumber,
        Integer innings,
        Integer over,
        String bucket,
        Integer points,
        LocalDateTime createdAt) {

    public static PredictionResponse from(Prediction prediction) {

        return new PredictionResponse(
                prediction.getId(),
                prediction.getMatch().getMatchCode(),
                prediction.getCycleNumber(),
                prediction.getInnings(),
                prediction.getOverNumber(),
                prediction.getBucket(),
                prediction.getPoints(),
                prediction.getCreatedAt());
    }
}
