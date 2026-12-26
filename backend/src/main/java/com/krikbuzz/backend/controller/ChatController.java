package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.ChatMessageResponse;
import com.krikbuzz.backend.dto.ChatRequest;
import com.krikbuzz.backend.entity.ChatMessage;
import com.krikbuzz.backend.repository.ChatMessageRepository;
import com.krikbuzz.backend.service.ChatService;
import com.krikbuzz.backend.service.MatchResolverService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/matches/{matchId}/chat")
public class ChatController {

        private final ChatService chatService;
        private final ChatMessageRepository chatMessageRepository;
        private final MatchResolverService matchResolverService;

        public ChatController(
                        ChatService chatService,
                        ChatMessageRepository chatMessageRepository,
                        MatchResolverService matchResolverService) {

                this.chatService = chatService;
                this.chatMessageRepository = chatMessageRepository;
                this.matchResolverService = matchResolverService;
        }

        @PreAuthorize("hasRole('FAN')")
        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        public ChatMessageResponse sendMessage(
                        @PathVariable String matchId,
                        @Valid @RequestBody ChatRequest request,
                        Authentication authentication) {

                Long resolvedMatchId = matchResolverService.resolveId(matchId);

                return chatService.sendMessage(
                                resolvedMatchId,
                                request,
                                authentication.getName());
        }

        @PreAuthorize("hasRole('FAN')")
        @GetMapping
        public List<ChatMessageResponse> getChatHistory(
                        @PathVariable String matchId) {

                Long resolvedMatchId = matchResolverService.resolveId(matchId);

                List<ChatMessage> messages = chatMessageRepository
                                .findTop100ByMatch_IdOrderByCreatedAtDescIdDesc(
                                                resolvedMatchId);

                return messages.stream()
                                .map(ChatMessageResponse::from)
                                .sorted(Comparator
                                                .comparing(ChatMessageResponse::createdAt)
                                                .thenComparing(ChatMessageResponse::id))
                                .toList();
        }
}