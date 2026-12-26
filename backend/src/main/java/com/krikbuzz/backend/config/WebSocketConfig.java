
package com.krikbuzz.backend.config;

import com.krikbuzz.backend.websocket.ChatWebSocketHandler;
import com.krikbuzz.backend.websocket.NativeBallWebSocketHandler;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.util.Arrays;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final NativeBallWebSocketHandler nativeBallWebSocketHandler;
    private final ChatWebSocketHandler chatWebSocketHandler;
    private final String[] allowedOrigins;

    public WebSocketConfig(
            NativeBallWebSocketHandler nativeBallWebSocketHandler,
            ChatWebSocketHandler chatWebSocketHandler,
            @Value("${app.cors.allowed-origins:http://localhost:5173}") String allowedOrigins) {

        this.nativeBallWebSocketHandler = nativeBallWebSocketHandler;

        this.chatWebSocketHandler = chatWebSocketHandler;

        this.allowedOrigins = Arrays.stream(
                allowedOrigins.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isBlank())
                .distinct()
                .toArray(String[]::new);
    }

    @Override
    public void registerWebSocketHandlers(
            WebSocketHandlerRegistry registry) {

        registry.addHandler(
                nativeBallWebSocketHandler,
                "/ws")
                .setAllowedOrigins(allowedOrigins);

        registry.addHandler(
                chatWebSocketHandler,
                "/ws/chat")
                .setAllowedOrigins(allowedOrigins);
    }
}
