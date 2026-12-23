package com.krikbuzz.backend.config;

import com.krikbuzz.backend.websocket.NativeBallWebSocketHandler;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final NativeBallWebSocketHandler nativeBallWebSocketHandler;

    public WebSocketConfig(
            NativeBallWebSocketHandler nativeBallWebSocketHandler) {

        this.nativeBallWebSocketHandler = nativeBallWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(
            WebSocketHandlerRegistry registry) {

        registry
                .addHandler(nativeBallWebSocketHandler, "/ws")
                .setAllowedOriginPatterns("http://localhost:5173");
    }
}