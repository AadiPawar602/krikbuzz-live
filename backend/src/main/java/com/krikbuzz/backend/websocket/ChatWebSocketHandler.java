
package com.krikbuzz.backend.websocket;

import com.krikbuzz.backend.dto.ChatMessageResponse;
import com.krikbuzz.backend.entity.ChatMessage;
import com.krikbuzz.backend.repository.ChatMessageRepository;
import com.krikbuzz.backend.repository.MatchRepository;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final ChatMessageRepository chatMessageRepository;
    private final MatchRepository matchRepository;
    private final ObjectMapper objectMapper;

    private final Map<Long, Set<ClientConnection>> connections = new ConcurrentHashMap<>();

    public ChatWebSocketHandler(
            ChatMessageRepository chatMessageRepository,
            MatchRepository matchRepository,
            ObjectMapper objectMapper) {

        this.chatMessageRepository = chatMessageRepository;
        this.matchRepository = matchRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session)
            throws Exception {

        Long matchId = extractMatchId(session);

        if (!matchRepository.existsById(matchId)) {
            session.close(CloseStatus.NOT_ACCEPTABLE.withReason(
                    "Match not found"));
            return;
        }

        ClientConnection connection = new ClientConnection(session);

        connections.computeIfAbsent(
                matchId,
                ignored -> ConcurrentHashMap.newKeySet()).add(connection);

        synchronized (connection) {

            List<ChatMessage> history = chatMessageRepository
                    .findTop100ByMatch_IdOrderByCreatedAtDescIdDesc(
                            matchId);

            history.stream()
                    .map(ChatMessageResponse::from)
                    .sorted(java.util.Comparator
                            .comparing(ChatMessageResponse::createdAt)
                            .thenComparing(ChatMessageResponse::id))
                    .forEach(message -> sendChatMessage(
                            connection, message));
        }
    }

    public void publish(ChatMessageResponse message) {

        Set<ClientConnection> matchConnections = connections.get(message.matchId());

        if (matchConnections == null) {
            return;
        }

        for (ClientConnection connection : matchConnections) {

            synchronized (connection) {

                if (!connection.session.isOpen()) {
                    removeConnection(message.matchId(), connection);
                    continue;
                }

                sendChatMessage(connection, message);
            }
        }
    }

    private void sendChatMessage(
            ClientConnection connection,
            ChatMessageResponse message) {

        if (message.id() <= connection.lastSentId) {
            return;
        }

        try {

            Map<String, Object> payload = Map.of(
                    "type", "chat",
                    "message", message);

            String json = objectMapper.writeValueAsString(payload);

            connection.session.sendMessage(new TextMessage(json));

            connection.lastSentId = message.id();

        } catch (IOException exception) {

            removeConnection(
                    message.matchId(),
                    connection);

            try {
                connection.session.close(
                        CloseStatus.SERVER_ERROR);
            } catch (IOException ignored) {
                // Session is already unavailable.
            }
        }
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        connections.forEach((matchId, matchConnections) -> matchConnections.removeIf(
                connection -> connection.session.getId()
                        .equals(session.getId())));

        connections.entrySet().removeIf(
                entry -> entry.getValue().isEmpty());
    }

    @Override
    public void handleTransportError(
            WebSocketSession session,
            Throwable exception) throws Exception {

        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }

    private void removeConnection(
            Long matchId,
            ClientConnection connection) {

        Set<ClientConnection> matchConnections = connections.get(matchId);

        if (matchConnections != null) {
            matchConnections.remove(connection);

            if (matchConnections.isEmpty()) {
                connections.remove(matchId, matchConnections);
            }
        }
    }

    private Long extractMatchId(WebSocketSession session) {

        String query = session.getUri().getQuery();

        if (query == null) {
            throw new IllegalArgumentException(
                    "matchId query parameter is required");
        }

        for (String parameter : query.split("&")) {

            String[] parts = parameter.split("=", 2);

            if (parts.length == 2
                    && "matchId".equals(
                            URLDecoder.decode(
                                    parts[0],
                                    StandardCharsets.UTF_8))) {

                try {
                    return Long.parseLong(
                            URLDecoder.decode(
                                    parts[1],
                                    StandardCharsets.UTF_8));
                } catch (NumberFormatException exception) {
                    throw new IllegalArgumentException(
                            "Invalid matchId");
                }
            }
        }

        throw new IllegalArgumentException(
                "matchId query parameter is required");
    }

    private static class ClientConnection {

        private final WebSocketSession session;
        private Long lastSentId = 0L;

        private ClientConnection(WebSocketSession session) {
            this.session = session;
        }
    }
}
