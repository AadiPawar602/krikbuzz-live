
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class CommentaryGenerationService {

        private static final Logger logger = LoggerFactory.getLogger(CommentaryGenerationService.class);

        private static final int MAX_OVERS = 20;
        private static final int MAX_WICKETS = 10;

        private final GeminiService geminiService;
        private final BallRepository ballRepository;
        private final BallCommentaryRepository commentaryRepository;
        private final JsonMapper objectMapper;

        private final Set<String> processingOvers = ConcurrentHashMap.newKeySet();

        public CommentaryGenerationService(
                        GeminiService geminiService,
                        BallRepository ballRepository,
                        BallCommentaryRepository commentaryRepository,
                        JsonMapper objectMapper) {

                this.geminiService = geminiService;
                this.ballRepository = ballRepository;
                this.commentaryRepository = commentaryRepository;
                this.objectMapper = objectMapper;
        }

        @Async("commentaryExecutor")
        @Transactional
        public void generateCommentary(Long ballId) {

                try {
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

                        try {
                                generateOverBatch(matchId, cycle, innings, over);
                        } finally {
                                processingOvers.remove(lockKey);
                        }

                } catch (GeminiUnavailableException exception) {
                        logger.warn(
                                        "Gemini unavailable. Commentary batch skipped for ball {}: {}",
                                        ballId,
                                        exception.getMessage());

                } catch (Exception exception) {
                        logger.error(
                                        "Unable to generate commentary batch for ball {}",
                                        ballId,
                                        exception);
                }
        }

        private void generateOverBatch(
                        Long matchId,
                        Integer cycle,
                        Integer innings,
                        Integer over) throws Exception {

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

                                Generate exactly one engaging, concise commentary sentence
                                for EACH supplied delivery.

                                Your commentary must be exciting, natural, varied,
                                and strictly accurate.

                                CRITICAL FACTUAL RULES:
                                - Use only the supplied delivery data.
                                - Never invent player names, shots, catches, fielding actions,
                                bowling actions, or match statistics.
                                - Never assume the match situation or batter intentions.
                                - Preserve the exact sequence number for every delivery.
                                - Include the supplied over and ball number.

                                COMMENTARY STYLE:
                                - Six runs: Start with "SIX!" and mention the six runs.
                                - Four runs: Start with "FOUR!" and mention the boundary.
                                - Other scoring deliveries: Describe the exact runs naturally.
                                - Dot ball: Use a concise phrase such as
                                "Dot ball!" or "No runs from that delivery."
                                - Wicket: Start with "OUT!" and mention the supplied wicket type.
                                - Illegal delivery: Explicitly identify it as an illegal delivery.
                                - Extras: Clearly distinguish batter runs and extra runs.

                                IMPORTANT:
                                - If batterRuns is 0 and extraRuns is 0, describe a dot ball
                                only when wicket is false.
                                - If wicket is true, always prioritize the wicket.
                                - Never call an illegal delivery a legal delivery.
                                - Never guess whether an illegal delivery was a wide or no-ball.
                                - Do not exaggerate or add unsupported match context.
                                - Keep each commentary to one sentence, preferably under 25 words.
                                - Avoid repeating identical sentence structures unnecessarily.

                                Return exactly one commentary for every supplied sequence number
                                using the supplied JSON response schema.

                                Do not omit, duplicate, or change sequence numbers.

                                Deliveries:
                                %s
                                """.formatted(deliveryData);

                String response = geminiService.generateCommentary(prompt);

                // Remove Markdown code fences if Gemini wraps its JSON response.
                String jsonResponse = response == null ? "" : response.trim();

                if (jsonResponse.startsWith("```")) {

                        int firstLineBreak = jsonResponse.indexOf('\n');
                        int closingFence = jsonResponse.lastIndexOf("```");

                        if (firstLineBreak < 0
                                        || closingFence <= firstLineBreak) {
                                throw new IllegalStateException(
                                                "Gemini returned malformed Markdown JSON");
                        }

                        jsonResponse = jsonResponse
                                        .substring(firstLineBreak + 1, closingFence)
                                        .trim();
                }

                JsonNode root = objectMapper.readTree(jsonResponse);
                JsonNode commentaries = root.path("commentaries");

                if (!commentaries.isArray()
                                || commentaries.size() != missingBalls.size()) {
                        throw new IllegalStateException(
                                        "Gemini returned an incorrect commentary count");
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

                        String generatedText = item.get("commentary")
                                        .asString()
                                        .replaceAll("\\s+", " ")
                                        .trim();

                        if (generatedText.isBlank()
                                        || generatedText.length() > 500) {
                                throw new IllegalStateException(
                                                "Gemini returned invalid commentary text");
                        }

                        if (generatedBySeq.putIfAbsent(seq, generatedText) != null) {
                                throw new IllegalStateException(
                                                "Gemini returned a duplicate sequence number");
                        }
                }

                List<BallCommentary> records = new ArrayList<>();

                for (Ball ball : missingBalls) {

                        String generated = generatedBySeq.get(ball.getSeq());

                        if (generated == null) {
                                throw new IllegalStateException(
                                                "Missing commentary for sequence " + ball.getSeq());
                        }

                        if (!Boolean.TRUE.equals(ball.getLegalDelivery())
                                        && !generated.toLowerCase().contains("illegal")) {

                                generated = String.format(
                                                "Illegal delivery: %d total run(s), including %d extra run(s).",
                                                ball.getTotalRuns(),
                                                ball.getExtraRuns());
                        }

                        BallCommentary commentary = new BallCommentary();
                        commentary.setBall(ball);
                        commentary.setCommentary(generated);

                        records.add(commentary);
                }

                commentaryRepository.saveAll(records);

                logger.info(
                                "Saved {} AI commentary records for match {}, cycle {}, innings {}, over {}",
                                records.size(),
                                matchId,
                                cycle,
                                innings,
                                over);
        }
}
