
package com.krikbuzz.backend.websocket;

import com.krikbuzz.backend.dto.ChatMessageResponse;
import org.springframework.stereotype.Component;

@Component
public class ChatWebSocketPublisher {

    private final ChatWebSocketHandler chatWebSocketHandler;

    public ChatWebSocketPublisher(
            ChatWebSocketHandler chatWebSocketHandler) {
        this.chatWebSocketHandler = chatWebSocketHandler;
    }

    public void publish(ChatMessageResponse message) {
        chatWebSocketHandler.publish(message);
    }
}
