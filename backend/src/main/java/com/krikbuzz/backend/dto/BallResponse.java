
package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.entity.Ball;

import java.time.LocalDateTime;

public record BallResponse(
        Long seq,
        Integer innings,
        Integer cycleNumber,
        Integer overNumber,
        Integer ballNumber,
        Integer batterRuns,
        Integer extraRuns,
        Integer totalRuns,
        Boolean wicket,
        Boolean legalDelivery,
        String wicketType,
        LocalDateTime createdAt) {

    public static BallResponse from(Ball ball) {
        return new BallResponse(
                ball.getSeq(),
                ball.getInnings(),
                ball.getCycleNumber(),
                ball.getOverNumber(),
                ball.getBallNumber(),
                ball.getBatterRuns(),
                ball.getExtraRuns(),
                ball.getTotalRuns(),
                ball.getWicket(),
                ball.getLegalDelivery(),
                ball.getWicketType(),
                ball.getCreatedAt());
    }
}
