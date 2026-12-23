package com.krikbuzz.backend.dto;

import java.time.LocalDateTime;

public record BallWebSocketMessage(
        String type,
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
}