
package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.entity.BallCommentary;

import java.time.LocalDateTime;

public record CommentaryResponse(
        Long id,
        Long ballId,
        Long seq,
        Integer innings,
        Integer overNumber,
        Integer ballNumber,
        String commentary,
        BallCommentary.Source source,
        LocalDateTime createdAt) {

    public static CommentaryResponse from(BallCommentary entity) {

        return new CommentaryResponse(
                entity.getId(),
                entity.getBall().getId(),
                entity.getBall().getSeq(),
                entity.getBall().getInnings(),
                entity.getBall().getOverNumber(),
                entity.getBall().getBallNumber(),
                entity.getCommentary(),
                entity.getSource(),
                entity.getCreatedAt());
    }
}
