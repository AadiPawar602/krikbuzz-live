
package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.entity.ChatMessage;

import java.time.LocalDateTime;

public record ChatMessageResponse(
        Long id,
        Long matchId,
        Long userId,
        String userName,
        String text,
        LocalDateTime createdAt) {

    public static ChatMessageResponse from(ChatMessage message) {

        return new ChatMessageResponse(
                message.getId(),
                message.getMatch().getId(),
                message.getUser().getId(),
                message.getUser().getName(),
                message.getText(),
                message.getCreatedAt());
    }
}
