
package com.krikbuzz.backend.service;

import com.krikbuzz.backend.entity.Ball;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FallbackCommentaryServiceTest {

    private final FallbackCommentaryService service = new FallbackCommentaryService();

    private Ball createBall(
            int batterRuns,
            int extraRuns,
            boolean wicket,
            boolean legalDelivery,
            String wicketType) {

        Ball ball = new Ball();

        ball.setOverNumber(4);
        ball.setBallNumber(3);
        ball.setBatterRuns(batterRuns);
        ball.setExtraRuns(extraRuns);
        ball.setTotalRuns(batterRuns + extraRuns);
        ball.setWicket(wicket);
        ball.setLegalDelivery(legalDelivery);
        ball.setWicketType(wicketType);

        return ball;
    }

    @Test
    void shouldGenerateDotBallCommentary() {

        Ball ball = createBall(0, 0, false, true, null);

        assertEquals(
                "Over 4, ball 3: Dot ball. No runs scored.",
                service.generateCommentary(ball));
    }

    @Test
    void shouldGenerateSingleRunCommentary() {

        Ball ball = createBall(1, 0, false, true, null);

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("One run credited"));
        assertTrue(result.contains("1 total run"));
    }

    @Test
    void shouldGenerateTwoRunsCommentary() {

        Ball ball = createBall(2, 0, false, true, null);

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("Two runs credited"));
        assertTrue(result.contains("2 total runs"));
    }

    @Test
    void shouldGenerateThreeRunsCommentary() {

        Ball ball = createBall(3, 0, false, true, null);

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("Three runs credited"));
        assertTrue(result.contains("3 total runs"));
    }

    @Test
    void shouldGenerateFourRunsCommentary() {

        Ball ball = createBall(4, 0, false, true, null);

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("FOUR runs"));
        assertTrue(result.contains("4 total runs"));
    }

    @Test
    void shouldGenerateSixRunsCommentary() {

        Ball ball = createBall(6, 0, false, true, null);

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("SIX runs"));
        assertTrue(result.contains("6 total runs"));
    }

    @Test
    void shouldGenerateWicketCommentary() {

        Ball ball = createBall(0, 0, true, true, "BOWLED");

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("WICKET!"));
        assertTrue(result.contains("bowled"));
        assertFalse(result.contains("Dot ball"));
    }

    @Test
    void shouldHandleIllegalDelivery() {

        Ball ball = createBall(0, 1, false, false, null);

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("Illegal delivery"));
        assertTrue(result.contains("1 extra run added"));
        assertTrue(result.contains("1 total run"));
        assertFalse(result.contains("Dot ball"));
    }

    @Test
    void shouldHandleBatterRunsAndExtrasTogether() {

        Ball ball = createBall(4, 1, false, false, null);

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("Illegal delivery"));
        assertTrue(result.contains("FOUR runs"));
        assertTrue(result.contains("1 extra run added"));
        assertTrue(result.contains("5 total runs"));
    }

    @Test
    void shouldHandleWicketWithoutWicketType() {

        Ball ball = createBall(0, 0, true, true, null);

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("WICKET!"));
        assertFalse(result.contains("null"));
        assertFalse(result.contains("Dot ball"));
    }

    @Test
    void shouldHandleMultipleExtras() {

        Ball ball = createBall(0, 3, false, false, null);

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("Illegal delivery"));
        assertTrue(result.contains("3 extra runs added"));
        assertTrue(result.contains("3 total runs"));
    }

    @Test
    void shouldNotDescribeIllegalZeroRunDeliveryAsDotBall() {

        Ball ball = createBall(0, 0, false, false, null);

        String result = service.generateCommentary(ball);

        assertTrue(result.contains("Illegal delivery"));
        assertFalse(result.contains("Dot ball"));
    }

    @Test
    void shouldPreserveOverAndBallNumber() {

        Ball ball = createBall(2, 0, false, true, null);

        ball.setOverNumber(19);
        ball.setBallNumber(6);

        assertTrue(
                service.generateCommentary(ball)
                        .startsWith("Over 19, ball 6:"));
    }

    @Test
    void shouldKeepCommentaryWithinDatabaseLimit() {

        Ball ball = createBall(
                4, 1, true, false, "RUN_OUT");

        String result = service.generateCommentary(ball);

        assertFalse(result.isBlank());
        assertTrue(result.length() <= 500);
    }
}
