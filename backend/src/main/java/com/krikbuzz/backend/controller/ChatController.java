
package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.ChatMessageResponse;
import com.krikbuzz.backend.dto.ChatRequest;
import com.krikbuzz.backend.entity.ChatMessage;
import com.krikbuzz.backend.repository.ChatMessageRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.service.ChatService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches/{matchId}/chat")
public class ChatController {

    private final ChatService chatService;
    private final ChatMessageRepository chatMessageRepository;
    private final MatchRepository matchRepository;

    public ChatController(
            ChatService chatService,
            ChatMessageRepository chatMessageRepository,
            MatchRepository matchRepository) {

        this.chatService = chatService;
        this.chatMessageRepository = chatMessageRepository;
        this.matchRepository = matchRepository;
    }

    @PreAuthorize("hasRole('FAN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChatMessageResponse sendMessage(
            @PathVariable Long matchId,
            @Valid @RequestBody ChatRequest request,
            Authentication authentication) {

        return chatService.sendMessage(
                matchId,
                request,
                authentication.getName());
    }

    @PreAuthorize("hasRole('FAN')")
    @GetMapping
    public List<ChatMessageResponse> getChatHistory(
            @PathVariable Long matchId) {

        if (!matchRepository.existsById(matchId)) {
            throw new IllegalArgumentException("Match not found");
        }

        List<ChatMessage> messages = chatMessageRepository
                .findTop100ByMatch_IdOrderByCreatedAtDescIdDesc(matchId);

        return messages.stream()
                .map(ChatMessageResponse::from)
                .sorted(java.util.Comparator
                        .comparing(ChatMessageResponse::createdAt)
                        .thenComparing(ChatMessageResponse::id))
                .toList();
    }
}
