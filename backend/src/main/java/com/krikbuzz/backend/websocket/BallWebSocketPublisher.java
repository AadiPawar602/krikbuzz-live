package com.krikbuzz.backend.websocket;

import com.krikbuzz.backend.entity.Ball;

import org.springframework.stereotype.Service;

@Service
public class BallWebSocketPublisher {

    private final NativeBallWebSocketHandler nativeBallWebSocketHandler;

    public BallWebSocketPublisher(
            NativeBallWebSocketHandler nativeBallWebSocketHandler) {

        this.nativeBallWebSocketHandler = nativeBallWebSocketHandler;
    }

    public void publish(Ball ball) {

        nativeBallWebSocketHandler.publish(ball);
    }
}