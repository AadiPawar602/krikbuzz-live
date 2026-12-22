
package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.entity.Ball;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class BallWebSocketPublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public BallWebSocketPublisher(
            SimpMessagingTemplate messagingTemplate) {

        this.messagingTemplate = messagingTemplate;
    }

    public void publish(Ball ball) {

        BallResponse response = BallResponse.from(ball);

        String destination = "/topic/matches/"
                + ball.getMatch().getMatchCode()
                + "/balls";

        messagingTemplate.convertAndSend(
                destination,
                response);
    }
}
