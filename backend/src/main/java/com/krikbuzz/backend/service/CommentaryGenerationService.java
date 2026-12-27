
package com.krikbuzz.backend.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import com.krikbuzz.backend.entity.Ball;
import com.krikbuzz.backend.entity.BallCommentary;
import com.krikbuzz.backend.repository.BallCommentaryRepository;
import com.krikbuzz.backend.repository.BallRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CommentaryGenerationService {

        private static final Logger logger = LoggerFactory.getLogger(
                        CommentaryGenerationService.class);

        private static final int MAX_OVERS = 20;
        private static final int MAX_WICKETS = 10;

        private final GeminiService geminiService;
        private final FallbackCommentaryService fallbackService;
        private final BallRepository ballRepository;
        private final BallCommentaryRepository commentaryRepository;
        private final JsonMapper objectMapper;

        private final Set<String> processingOvers = ConcurrentHashMap.newKeySet();

        public CommentaryGenerationService(
                        GeminiService geminiService,
                        FallbackCommentaryService fallbackService,
                        BallRepository ballRepository,
                        BallCommentaryRepository commentaryRepository,
                        JsonMapper objectMapper) {

                this.geminiService = geminiService;
                this.fallbackService = fallbackService;
                this.ballRepository = ballRepository;
                this.commentaryRepository = commentaryRepository;
                this.objectMapper = objectMapper;
        }

        // Live commentary: AI is permitted within the request budget.
        @Async("commentaryExecutor")
        @Transactional
        public void generateCommentary(Long ballId) {

                processCommentary(ballId, true);
        }

        // Historical recovery: deterministic commentary only.
        @Async("commentaryExecutor")
        @Transactional
        public void recoverCommentary(Long ballId) {

                processCommentary(ballId, false);
        }

        private void processCommentary(
                        Long ballId,
                        boolean allowAi) {

                Ball triggerBall = ballRepository.findById(ballId)
                                .orElseThrow(() -> new IllegalArgumentException("Ball not found"));

                Long matchId = triggerBall.getMatch().getId();
                Integer cycle = triggerBall.getCycleNumber();
                Integer innings = triggerBall.getInnings();
                Integer over = triggerBall.getOverNumber();

                long legalBallsInOver = ballRepository
                                .countByMatch_IdAndCycleNumberAndInningsAndOverNumberAndLegalDeliveryTrue(
                                                matchId, cycle, innings, over);

                long legalBallsInInnings = ballRepository
                                .countByMatch_IdAndCycleNumberAndInningsAndLegalDeliveryTrue(
                                                matchId, cycle, innings);

                long wickets = ballRepository
                                .countByMatch_IdAndCycleNumberAndInningsAndWicketTrue(
                                                matchId, cycle, innings);

                boolean overComplete = legalBallsInOver >= 6;

                boolean inningsComplete = legalBallsInInnings >= MAX_OVERS * 6
                                || wickets >= MAX_WICKETS;

                if (!overComplete && !inningsComplete) {
                        return;
                }

                String lockKey = matchId + "-"
                                + cycle + "-"
                                + innings + "-"
                                + over;

                if (!processingOvers.add(lockKey)) {
                        return;
                }

                boolean releaseAfterTransaction = false;

                try {

                        if (TransactionSynchronizationManager
                                        .isSynchronizationActive()) {

                                TransactionSynchronizationManager
                                                .registerSynchronization(
                                                                new TransactionSynchronization() {

                                                                        @Override
                                                                        public void afterCompletion(
                                                                                        int status) {

                                                                                processingOvers.remove(
                                                                                                lockKey);
                                                                        }
                                                                });

                                releaseAfterTransaction = true;
                        }

                        generateOverBatch(
                                        matchId,
                                        cycle,
                                        innings,
                                        over,
                                        allowAi);

                } finally {

                        if (!releaseAfterTransaction) {
                                processingOvers.remove(lockKey);
                        }
                }
        }

        private void generateOverBatch(
                        Long matchId,
                        Integer cycle,
                        Integer innings,
                        Integer over,
                        boolean allowAi) {

                List<Ball> balls = ballRepository
                                .findByMatch_IdAndCycleNumberAndInningsAndOverNumberOrderBySeqAsc(
                                                matchId, cycle, innings, over);

                if (balls.isEmpty()) {
                        return;
                }

                List<Long> ballIds = balls.stream()
                                .map(Ball::getId)
                                .toList();

                Set<Long> existingBallIds = new HashSet<>();

                commentaryRepository.findByBall_IdIn(ballIds)
                                .forEach(commentary -> existingBallIds.add(
                                                commentary.getBall().getId()));

                List<Ball> missingBalls = balls.stream()
                                .filter(ball -> !existingBallIds.contains(ball.getId()))
                                .toList();

                if (missingBalls.isEmpty()) {
                        return;
                }

                Map<Long, String> generatedBySeq = Map.of();

                // Only live processing may consume AI quota.
                if (allowAi && geminiService.isCommentaryAvailable()) {

                        try {

                                generatedBySeq = generateAiCommentaries(missingBalls);

                        } catch (GeminiUnavailableException exception) {

                                logger.warn(
                                                "Gemini unavailable for match {}, cycle {}, "
                                                                + "innings {}, over {}. Using fallback.",
                                                matchId, cycle, innings, over);

                        } catch (Exception exception) {

                                logger.warn(
                                                "AI commentary generation or validation failed "
                                                                + "for match {}, cycle {}, innings {}, "
                                                                + "over {}. Using fallback. Error: {}",
                                                matchId,
                                                cycle,
                                                innings,
                                                over,
                                                exception.getClass().getSimpleName());
                        }
                }

                List<BallCommentary> records = new ArrayList<>();

                int aiCount = 0;
                int fallbackCount = 0;

                for (Ball ball : missingBalls) {

                        String generated = generatedBySeq.get(ball.getSeq());

                        BallCommentary.Source source;

                        boolean invalidIllegalDelivery = generated != null
                                        && !Boolean.TRUE.equals(
                                                        ball.getLegalDelivery())
                                        && !generated
                                                        .toLowerCase(Locale.ROOT)
                                                        .contains("illegal");

                        if (generated == null
                                        || generated.isBlank()
                                        || invalidIllegalDelivery) {

                                generated = fallbackService.generateCommentary(ball);

                                source = BallCommentary.Source.FALLBACK;

                                fallbackCount++;

                        } else {

                                source = BallCommentary.Source.AI;

                                aiCount++;
                        }

                        BallCommentary commentary = new BallCommentary();

                        commentary.setBall(ball);
                        commentary.setCommentary(generated);
                        commentary.setSource(source);

                        records.add(commentary);
                }

                commentaryRepository.saveAll(records);

                logger.info(
                                "Prepared {} commentary records: AI={}, FALLBACK={}, "
                                                + "match={}, cycle={}, innings={}, over={}",
                                records.size(),
                                aiCount,
                                fallbackCount,
                                matchId,
                                cycle,
                                innings,
                                over);
        }

        private Map<Long, String> generateAiCommentaries(
                        List<Ball> missingBalls) throws Exception {

                StringBuilder deliveryData = new StringBuilder();

                for (Ball ball : missingBalls) {

                        deliveryData.append("""
                                        {
                                          "seq": %d,
                                          "innings": %d,
                                          "over": %d,
                                          "ball": %d,
                                          "batterRuns": %d,
                                          "extraRuns": %d,
                                          "totalRuns": %d,
                                          "wicket": %s,
                                          "wicketType": "%s",
                                          "legalDelivery": %s
                                        }
                                        """.formatted(
                                        ball.getSeq(),
                                        ball.getInnings(),
                                        ball.getOverNumber(),
                                        ball.getBallNumber(),
                                        ball.getBatterRuns(),
                                        ball.getExtraRuns(),
                                        ball.getTotalRuns(),
                                        ball.getWicket(),
                                        ball.getWicketType() == null
                                                        ? "Not applicable"
                                                        : ball.getWicketType(),
                                        ball.getLegalDelivery()));
                }

                String prompt = """
                                You are a professional live cricket commentator.

                                Generate exactly one engaging, concise commentary
                                sentence for EACH supplied delivery.

                                Your commentary must be natural, varied,
                                and strictly accurate.

                                CRITICAL FACTUAL RULES:
                                - Use only the supplied delivery data.
                                - Never invent player names, shots, catches,
                                  fielding actions, bowling actions or statistics.
                                - Never assume batter intentions or match context.
                                - Preserve the exact sequence number.
                                - Include the supplied over and ball number.
                                - Preserve all recorded run values.
                                - Never assume four or six runs were scored
                                  through a boundary.

                                COMMENTARY STYLE:
                                - Six batter runs: Mention the six batter runs.
                                - Four batter runs: Mention the four batter runs.
                                - Other scoring deliveries: Describe exact runs.
                                - Wicket: Start with OUT! and include the supplied
                                  wicket type when available.
                                - Illegal delivery: Explicitly identify it as illegal.
                                - Extras: Distinguish batter runs and extra runs.

                                IMPORTANT:
                                - Describe a dot ball only when the delivery is
                                  legal, wicket is false and totalRuns is zero.
                                - Prioritize wickets when wicket is true.
                                - Never guess whether an illegal delivery
                                  was a wide or no-ball.
                                - Never invent unsupported match context.
                                - Keep commentary concise and under 500 characters.

                                Return exactly one commentary for every supplied
                                sequence number using the JSON response schema.

                                Do not omit, duplicate or change sequence numbers.

                                Deliveries:
                                %s
                                """.formatted(deliveryData);

                String response = geminiService.generateCommentary(prompt);

                String jsonResponse = response == null ? "" : response.trim();

                // Remove Markdown fences when present.
                if (jsonResponse.startsWith("```")) {

                        int firstLineBreak = jsonResponse.indexOf('\n');

                        int closingFence = jsonResponse.lastIndexOf("```");

                        if (firstLineBreak < 0
                                        || closingFence <= firstLineBreak) {

                                throw new IllegalStateException(
                                                "Gemini returned malformed Markdown JSON");
                        }

                        jsonResponse = jsonResponse
                                        .substring(
                                                        firstLineBreak + 1,
                                                        closingFence)
                                        .trim();
                }

                JsonNode root = objectMapper.readTree(jsonResponse);

                JsonNode commentaries = root.path("commentaries");

                if (!commentaries.isArray()
                                || commentaries.size() != missingBalls.size()) {

                        throw new IllegalStateException(
                                        "Gemini returned an incorrect commentary count");
                }

                Set<Long> expectedSequences = new HashSet<>();

                for (Ball ball : missingBalls) {
                        expectedSequences.add(ball.getSeq());
                }

                Map<Long, String> generatedBySeq = new HashMap<>();

                for (JsonNode item : commentaries) {

                        if (!item.hasNonNull("seq")
                                        || !item.hasNonNull("commentary")) {

                                throw new IllegalStateException(
                                                "Gemini returned an incomplete commentary entry");
                        }

                        if (!item.get("seq").isIntegralNumber()
                                        || !item.get("commentary").isString()) {

                                throw new IllegalStateException(
                                                "Gemini returned invalid commentary field types");
                        }

                        long seq = item.get("seq").asLong();

                        if (!expectedSequences.contains(seq)) {

                                throw new IllegalStateException(
                                                "Gemini returned an unexpected sequence number");
                        }

                        String generatedText = item.get("commentary")
                                        .asString()
                                        .replaceAll("\\s+", " ")
                                        .trim();

                        if (generatedText.isBlank()
                                        || generatedText.length() > 500) {

                                throw new IllegalStateException(
                                                "Gemini returned invalid commentary text");
                        }

                        if (generatedBySeq.putIfAbsent(
                                        seq, generatedText) != null) {

                                throw new IllegalStateException(
                                                "Gemini returned a duplicate sequence number");
                        }
                }

                for (Ball ball : missingBalls) {

                        if (!generatedBySeq.containsKey(ball.getSeq())) {

                                throw new IllegalStateException(
                                                "Missing commentary for sequence "
                                                                + ball.getSeq());
                        }
                }

                return generatedBySeq;
        }
}
