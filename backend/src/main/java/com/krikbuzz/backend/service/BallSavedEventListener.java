
package com.krikbuzz.backend.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.krikbuzz.backend.websocket.BallWebSocketPublisher;

@Component
public class BallSavedEventListener {

    private final BallWebSocketPublisher publisher;
    private final PredictionScoringService predictionScoringService;

    public BallSavedEventListener(
            BallWebSocketPublisher publisher,
            PredictionScoringService predictionScoringService) {
        this.publisher = publisher;
        this.predictionScoringService = predictionScoringService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleBallSaved(BallSavedEvent event) {

        // Publish the ball immediately to connected fans.
        publisher.publish(event.ball());

        // Score predictions after publishing the live update.
        predictionScoringService.scoreCompletedOver(event.ball());
    }
}
