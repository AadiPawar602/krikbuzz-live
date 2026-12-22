
package com.krikbuzz.backend.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class BallSavedEventListener {

    private final BallWebSocketPublisher ballWebSocketPublisher;

    public BallSavedEventListener(
            BallWebSocketPublisher ballWebSocketPublisher) {
        this.ballWebSocketPublisher = ballWebSocketPublisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleBallSaved(BallSavedEvent event) {

        ballWebSocketPublisher.publish(event.ball());
    }
}
