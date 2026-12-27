
package com.krikbuzz.backend.service;

import com.krikbuzz.backend.repository.BallCommentaryRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class CommentaryRecoveryScheduler {

    private static final Logger logger = LoggerFactory.getLogger(
            CommentaryRecoveryScheduler.class);

    private static final int BATCH_SIZE = 2;

    private final BallCommentaryRepository commentaryRepository;

    private final CommentaryGenerationService commentaryGenerationService;

    public CommentaryRecoveryScheduler(
            BallCommentaryRepository commentaryRepository,
            CommentaryGenerationService commentaryGenerationService) {

        this.commentaryRepository = commentaryRepository;
        this.commentaryGenerationService = commentaryGenerationService;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void recoverMissingCommentary() {

        try {

            List<Long> ballIds = commentaryRepository
                    .findCompletedOversMissingCommentary(
                            PageRequest.of(0, BATCH_SIZE));

            if (ballIds.isEmpty()) {
                return;
            }

            logger.info(
                    "Found {} completed overs requiring "
                            + "fallback commentary recovery",
                    ballIds.size());

            for (Long ballId : ballIds) {

                // Historical recovery must not consume AI quota.
                commentaryGenerationService
                        .recoverCommentary(ballId);
            }

        } catch (Exception exception) {

            logger.error(
                    "Commentary recovery scan failed",
                    exception);
        }
    }
}
