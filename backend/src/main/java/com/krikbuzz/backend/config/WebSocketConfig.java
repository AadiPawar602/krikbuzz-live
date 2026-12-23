
package com.krikbuzz.backend.config;

import com.krikbuzz.backend.websocket.ChatWebSocketHandler;
import com.krikbuzz.backend.websocket.NativeBallWebSocketHandler;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final NativeBallWebSocketHandler nativeBallWebSocketHandler;
    private final ChatWebSocketHandler chatWebSocketHandler;

    public WebSocketConfig(
            NativeBallWebSocketHandler nativeBallWebSocketHandler,
            ChatWebSocketHandler chatWebSocketHandler) {

        this.nativeBallWebSocketHandler = nativeBallWebSocketHandler;
        this.chatWebSocketHandler = chatWebSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(
            WebSocketHandlerRegistry registry) {

        registry.addHandler(
                nativeBallWebSocketHandler,
                "/ws").setAllowedOriginPatterns("http://localhost:5173");

        registry.addHandler(
                chatWebSocketHandler,
                "/ws/chat").setAllowedOriginPatterns("http://localhost:5173");
    }
}
