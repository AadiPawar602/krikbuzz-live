
package com.krikbuzz.backend.websocket;

import tools.jackson.databind.ObjectMapper;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.BallWebSocketMessage;
import com.krikbuzz.backend.entity.Ball;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.service.MatchResolverService;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class NativeBallWebSocketHandler extends TextWebSocketHandler {

    private final MatchResolverService matchResolverService;
    private final BallRepository ballRepository;
    private final ObjectMapper objectMapper;

    private final Map<Long, Map<String, ClientConnection>> connections = new ConcurrentHashMap<>();

    public NativeBallWebSocketHandler(
            MatchResolverService matchResolverService,
            BallRepository ballRepository,
            ObjectMapper objectMapper) {

        this.matchResolverService = matchResolverService;
        this.ballRepository = ballRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session)
            throws Exception {

        if (session.getUri() == null) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        Map<String, String> queryParams;

        try {

            queryParams = parseQuery(
                    session.getUri().getRawQuery());

        } catch (IllegalArgumentException exception) {

            session.close(CloseStatus.BAD_DATA);
            return;
        }

        String matchIdValue = queryParams.get("matchId");
        String sinceValue = queryParams.get("since");

        if (matchIdValue == null
                || matchIdValue.isBlank()
                || sinceValue == null
                || sinceValue.isBlank()) {

            session.close(CloseStatus.BAD_DATA);
            return;
        }

        Long matchId;
        Long since;

        // Validate the replay sequence independently.
        try {

            since = Long.parseLong(sinceValue);

            if (since < 0) {
                throw new NumberFormatException();
            }

        } catch (NumberFormatException exception) {

            session.close(CloseStatus.BAD_DATA);
            return;
        }

        // Resolve both public match codes and numeric IDs.
        try {

            matchId = matchResolverService.resolveId(
                    matchIdValue);

        } catch (MatchNotFoundException exception) {

            session.close(CloseStatus.NOT_ACCEPTABLE);
            return;

        } catch (IllegalArgumentException exception) {

            session.close(CloseStatus.BAD_DATA);
            return;
        }

        ClientConnection connection = new ClientConnection(session, since);

        Map<String, ClientConnection> matchConnections = connections.computeIfAbsent(
                matchId,
                ignored -> new ConcurrentHashMap<>());

        try {

            /*
             * Register the connection while holding its lock.
             * Live publishers must wait until replay finishes.
             */
            synchronized (connection) {

                matchConnections.put(
                        session.getId(), connection);

                List<BallResponse> missedBalls = ballRepository
                        .findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
                                matchId,
                                since)
                        .stream()
                        .map(BallResponse::from)
                        .toList();

                for (BallResponse ball : missedBalls) {

                    if (ball.seq() > connection.lastSentSeq) {
                        sendBall(connection, ball);
                    }
                }

                connection.replaying = false;
            }

        } catch (Exception exception) {

            removeConnection(matchId, session.getId());

            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        }
    }

    public void publish(Ball ball) {

        Long matchId = ball.getMatch().getId();

        Map<String, ClientConnection> matchConnections = connections.get(matchId);

        if (matchConnections == null) {
            return;
        }

        BallResponse response = BallResponse.from(ball);

        for (Map.Entry<String, ClientConnection> entry : matchConnections.entrySet()) {

            ClientConnection connection = entry.getValue();

            synchronized (connection) {

                if (!connection.session.isOpen()) {

                    removeConnection(
                            matchId, entry.getKey());

                    continue;
                }

                if (response.seq() <= connection.lastSentSeq) {
                    continue;
                }

                try {

                    /*
                     * Normally the next sequence is delivered directly.
                     * If an event arrives out of order, fetch the missing
                     * committed balls before sending the current one.
                     */
                    if (response.seq() > connection.lastSentSeq + 1) {

                        List<BallResponse> missingBalls = ballRepository
                                .findByMatch_IdAndSeqGreaterThanOrderBySeqAsc(
                                        matchId,
                                        connection.lastSentSeq)
                                .stream()
                                .map(BallResponse::from)
                                .toList();

                        for (BallResponse missingBall : missingBalls) {

                            if (missingBall.seq() > connection.lastSentSeq) {

                                sendBall(
                                        connection,
                                        missingBall);
                            }
                        }

                    } else {

                        sendBall(connection, response);
                    }

                } catch (Exception exception) {

                    removeConnection(
                            matchId, entry.getKey());

                    try {

                        if (connection.session.isOpen()) {

                            connection.session.close(
                                    CloseStatus.SERVER_ERROR);
                        }

                    } catch (IOException ignored) {

                        // Connection is already unavailable.
                    }
                }
            }
        }
    }

    private void sendBall(
            ClientConnection connection,
            BallResponse ball) throws IOException {

        if (ball.seq() <= connection.lastSentSeq) {
            return;
        }

        BallWebSocketMessage message = new BallWebSocketMessage(
                "ball",
                ball.seq(),
                ball.innings(),
                ball.cycleNumber(),
                ball.overNumber(),
                ball.ballNumber(),
                ball.batterRuns(),
                ball.extraRuns(),
                ball.totalRuns(),
                ball.wicket(),
                ball.legalDelivery(),
                ball.wicketType(),
                ball.createdAt());

        String json = objectMapper.writeValueAsString(message);

        connection.session.sendMessage(
                new TextMessage(json));

        connection.lastSentSeq = ball.seq();
    }

    private Map<String, String> parseQuery(String query) {

        Map<String, String> params = new ConcurrentHashMap<>();

        if (query == null || query.isBlank()) {
            return params;
        }

        for (String pair : query.split("&")) {

            String[] parts = pair.split("=", 2);

            if (parts.length == 2) {

                String key = URLDecoder.decode(
                        parts[0],
                        StandardCharsets.UTF_8);

                String value = URLDecoder.decode(
                        parts[1],
                        StandardCharsets.UTF_8);

                params.put(key, value);
            }
        }

        return params;
    }

    private void removeConnection(
            Long matchId,
            String sessionId) {

        Map<String, ClientConnection> matchConnections = connections.get(matchId);

        if (matchConnections != null) {

            matchConnections.remove(sessionId);

            if (matchConnections.isEmpty()) {

                connections.remove(
                        matchId, matchConnections);
            }
        }
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        connections.forEach(
                (matchId, matchConnections) -> {

                    matchConnections.remove(
                            session.getId());

                    if (matchConnections.isEmpty()) {

                        connections.remove(
                                matchId,
                                matchConnections);
                    }
                });
    }

    private static class ClientConnection {

        private final WebSocketSession session;

        private boolean replaying = true;

        private Long lastSentSeq;

        private ClientConnection(
                WebSocketSession session,
                Long since) {

            this.session = session;
            this.lastSentSeq = since;
        }
    }
}
