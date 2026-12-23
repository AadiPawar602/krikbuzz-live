
package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.ChatMessageResponse;
import com.krikbuzz.backend.dto.ChatRequest;
import com.krikbuzz.backend.entity.ChatMessage;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.entity.User;
import com.krikbuzz.backend.repository.ChatMessageRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.websocket.ChatWebSocketHandler;

import org.springframework.stereotype.Service;

@Service
public class ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final ChatRateLimitService chatRateLimitService;
    private final ChatModerationService chatModerationService;
    private final ChatWebSocketHandler chatWebSocketHandler;

    public ChatService(
            ChatMessageRepository chatMessageRepository,
            MatchRepository matchRepository,
            UserRepository userRepository,
            ChatRateLimitService chatRateLimitService,
            ChatModerationService chatModerationService,
            ChatWebSocketHandler chatWebSocketHandler) {

        this.chatMessageRepository = chatMessageRepository;
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
        this.chatRateLimitService = chatRateLimitService;
        this.chatModerationService = chatModerationService;
        this.chatWebSocketHandler = chatWebSocketHandler;
    }

    public ChatMessageResponse sendMessage(
            Long matchId,
            ChatRequest request,
            String userEmail) {

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Match not found"));

        chatRateLimitService.checkRateLimit(user.getId());

        boolean allowed = chatModerationService.isMessageAllowed(
                request.text());

        if (!allowed) {
            throw new ChatModerationRejectedException(
                    "Your message was rejected by AI moderation.");
        }

        return saveMessage(match, user, request);
    }

    private ChatMessageResponse saveMessage(
            Match match,
            User user,
            ChatRequest request) {

        ChatMessage message = new ChatMessage();

        message.setMatch(match);
        message.setUser(user);
        message.setText(request.text().trim());

        ChatMessage saved = chatMessageRepository.save(message);

        ChatMessageResponse response = new ChatMessageResponse(
                saved.getId(),
                match.getId(),
                user.getId(),
                user.getName(),
                saved.getText(),
                saved.getCreatedAt());

        // Broadcast the persisted message to connected chat clients.
        chatWebSocketHandler.publish(response);

        return response;
    }
}
