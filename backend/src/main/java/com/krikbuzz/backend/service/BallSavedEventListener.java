
package com.krikbuzz.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.krikbuzz.backend.websocket.BallWebSocketPublisher;

@Component
public class BallSavedEventListener {

    private static final Logger logger = LoggerFactory.getLogger(BallSavedEventListener.class);

    private final BallWebSocketPublisher publisher;
    private final PredictionScoringService predictionScoringService;
    private final CommentaryGenerationService commentaryGenerationService;

    public BallSavedEventListener(
            BallWebSocketPublisher publisher,
            PredictionScoringService predictionScoringService,
            CommentaryGenerationService commentaryGenerationService) {

        this.publisher = publisher;
        this.predictionScoringService = predictionScoringService;
        this.commentaryGenerationService = commentaryGenerationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleBallSaved(BallSavedEvent event) {

        // 1. Publish the delivery immediately.
        publisher.publish(event.ball());

        // 2. Schedule AI commentary independently.
        try {
            commentaryGenerationService.generateCommentary(
                    event.ball().getId());
        } catch (RuntimeException exception) {
            logger.error(
                    "Unable to schedule commentary for ball {}",
                    event.ball().getId(),
                    exception);
        }

        // 3. Score predictions.
        predictionScoringService.scoreCompletedOver(event.ball());
    }
}
