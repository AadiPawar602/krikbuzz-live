
package com.krikbuzz.backend.service;

import com.krikbuzz.backend.entity.Ball;
import com.krikbuzz.backend.entity.BallCommentary;
import com.krikbuzz.backend.entity.Match;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.BallCommentaryRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CommentaryGenerationServiceTest {

    private GeminiService geminiService;
    private BallRepository ballRepository;
    private BallCommentaryRepository commentaryRepository;

    private CommentaryGenerationService service;

    private List<Ball> balls;

    @BeforeEach
    void setUp() {

        geminiService = mock(GeminiService.class);

        ballRepository = mock(BallRepository.class);

        commentaryRepository = mock(BallCommentaryRepository.class);

        service = new CommentaryGenerationService(
                geminiService,
                new FallbackCommentaryService(),
                ballRepository,
                commentaryRepository,
                JsonMapper.builder().build());

        Match match = mock(Match.class);

        when(match.getId()).thenReturn(1L);

        balls = new ArrayList<>();

        for (int i = 1; i <= 6; i++) {

            Ball ball = spy(new Ball());

            doReturn((long) i).when(ball).getId();

            ball.setMatch(match);
            ball.setSeq((long) i);
            ball.setCycleNumber(1);
            ball.setInnings(1);
            ball.setOverNumber(1);
            ball.setBallNumber(i);
            ball.setBatterRuns(1);
            ball.setExtraRuns(0);
            ball.setTotalRuns(1);
            ball.setWicket(false);
            ball.setLegalDelivery(true);

            balls.add(ball);
        }

        when(ballRepository.findById(6L))
                .thenReturn(Optional.of(balls.get(5)));

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndOverNumberAndLegalDeliveryTrue(
                        1L, 1, 1, 1))
                .thenReturn(6L);

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndLegalDeliveryTrue(
                        1L, 1, 1))
                .thenReturn(6L);

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndWicketTrue(
                        1L, 1, 1))
                .thenReturn(0L);

        when(ballRepository
                .findByMatch_IdAndCycleNumberAndInningsAndOverNumberOrderBySeqAsc(
                        1L, 1, 1, 1))
                .thenReturn(balls);

        when(commentaryRepository.findByBall_IdIn(anyList()))
                .thenReturn(List.of());
    }

    private String validAiResponse() {

        List<String> entries = new ArrayList<>();

        for (int i = 1; i <= 6; i++) {

            entries.add("""
                    {
                      "seq": %d,
                      "commentary": "Over 1, ball %d: One run credited to the batter."
                    }
                    """.formatted(i, i));
        }

        return "{\"commentaries\":["
                + String.join(",", entries)
                + "]}";
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private List<BallCommentary> captureSavedRecords() {

        ArgumentCaptor<List<BallCommentary>> captor = ArgumentCaptor.forClass((Class) List.class);

        verify(commentaryRepository)
                .saveAll(captor.capture());

        return captor.getValue();
    }

    private void assertFallbackRecords(
            List<BallCommentary> records,
            int expectedCount) {

        assertEquals(expectedCount, records.size());

        for (BallCommentary record : records) {

            assertEquals(
                    BallCommentary.Source.FALLBACK,
                    record.getSource());

            assertNotNull(record.getBall());

            assertFalse(record.getCommentary().isBlank());

            assertTrue(
                    record.getCommentary().length() <= 500);
        }
    }

    @Test
    void shouldSaveAiCommentaryWhenGeminiAvailable() {

        when(geminiService.isCommentaryAvailable())
                .thenReturn(true);

        when(geminiService.generateCommentary(anyString()))
                .thenReturn(validAiResponse());

        service.generateCommentary(6L);

        List<BallCommentary> records = captureSavedRecords();

        assertEquals(6, records.size());

        for (BallCommentary record : records) {

            assertEquals(
                    BallCommentary.Source.AI,
                    record.getSource());

            assertTrue(
                    record.getCommentary()
                            .contains("One run credited"));
        }

        verify(geminiService)
                .generateCommentary(anyString());
    }

    @Test
    void shouldUseFallbackWhenAiQuotaUnavailable() {

        when(geminiService.isCommentaryAvailable())
                .thenReturn(false);

        service.generateCommentary(6L);

        assertFallbackRecords(
                captureSavedRecords(), 6);

        verify(geminiService, never())
                .generateCommentary(anyString());
    }

    @Test
    void shouldUseFallbackWhenGeminiThrowsException() {

        when(geminiService.isCommentaryAvailable())
                .thenReturn(true);

        when(geminiService.generateCommentary(anyString()))
                .thenThrow(
                        new GeminiUnavailableException(
                                "Quota exhausted"));

        service.generateCommentary(6L);

        assertFallbackRecords(
                captureSavedRecords(), 6);
    }

    @Test
    void shouldUseFallbackWhenAiReturnsMalformedJson() {

        when(geminiService.isCommentaryAvailable())
                .thenReturn(true);

        when(geminiService.generateCommentary(anyString()))
                .thenReturn("{invalid-json");

        service.generateCommentary(6L);

        assertFallbackRecords(
                captureSavedRecords(), 6);
    }

    @Test
    void shouldUseFallbackWhenAiReturnsMissingEntries() {

        when(geminiService.isCommentaryAvailable())
                .thenReturn(true);

        when(geminiService.generateCommentary(anyString()))
                .thenReturn("""
                        {
                          "commentaries": [
                            {
                              "seq": 1,
                              "commentary": "One run."
                            }
                          ]
                        }
                        """);

        service.generateCommentary(6L);

        assertFallbackRecords(
                captureSavedRecords(), 6);
    }

    @Test
    void shouldUseFallbackWhenAiReturnsDuplicateSequences() {

        when(geminiService.isCommentaryAvailable())
                .thenReturn(true);

        String duplicateResponse = validAiResponse()
                .replace("\"seq\": 2", "\"seq\": 1");

        when(geminiService.generateCommentary(anyString()))
                .thenReturn(duplicateResponse);

        service.generateCommentary(6L);

        assertFallbackRecords(
                captureSavedRecords(), 6);
    }

    @Test
    void shouldUseFallbackWhenAiReturnsUnexpectedSequence() {

        when(geminiService.isCommentaryAvailable())
                .thenReturn(true);

        String invalidResponse = validAiResponse()
                .replace("\"seq\": 6", "\"seq\": 999");

        when(geminiService.generateCommentary(anyString()))
                .thenReturn(invalidResponse);

        service.generateCommentary(6L);

        assertFallbackRecords(
                captureSavedRecords(), 6);
    }

    @Test
    void shouldRecoverHistoricalCommentaryWithoutAi() {

        service.recoverCommentary(6L);

        assertFallbackRecords(
                captureSavedRecords(), 6);

        verifyNoInteractions(geminiService);
    }

    @Test
    void shouldNotRegenerateExistingCommentary() {

        List<BallCommentary> existingRecords = new ArrayList<>();

        for (Ball ball : balls) {

            BallCommentary commentary = new BallCommentary();

            commentary.setBall(ball);

            commentary.setCommentary(
                    "Existing commentary");

            existingRecords.add(commentary);
        }

        when(commentaryRepository.findByBall_IdIn(anyList()))
                .thenReturn(existingRecords);

        service.generateCommentary(6L);

        verify(commentaryRepository, never())
                .saveAll(anyList());

        verifyNoInteractions(geminiService);
    }

    @Test
    void shouldRecoverOnlyMissingCommentary() {

        BallCommentary existing = new BallCommentary();

        existing.setBall(balls.get(0));
        existing.setCommentary("Existing commentary");

        when(commentaryRepository.findByBall_IdIn(anyList()))
                .thenReturn(List.of(existing));

        service.recoverCommentary(6L);

        List<BallCommentary> records = captureSavedRecords();

        assertFallbackRecords(records, 5);

        assertTrue(records.stream()
                .noneMatch(record -> record.getBall().getId().equals(1L)));

        verifyNoInteractions(geminiService);
    }

    @Test
    void shouldSkipIncompleteOver() {

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndOverNumberAndLegalDeliveryTrue(
                        1L, 1, 1, 1))
                .thenReturn(5L);

        service.generateCommentary(6L);

        verify(commentaryRepository, never())
                .saveAll(anyList());

        verifyNoInteractions(geminiService);
    }

    @Test
    void shouldProcessIncompleteOverWhenInningsEnds() {

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndOverNumberAndLegalDeliveryTrue(
                        1L, 1, 1, 1))
                .thenReturn(5L);

        when(ballRepository
                .countByMatch_IdAndCycleNumberAndInningsAndWicketTrue(
                        1L, 1, 1))
                .thenReturn(10L);

        service.recoverCommentary(6L);

        assertFallbackRecords(
                captureSavedRecords(), 6);

        verifyNoInteractions(geminiService);
    }

    @Test
    void shouldReplaceInvalidIllegalDeliveryAiCommentary() {

        Ball illegalBall = balls.get(0);

        illegalBall.setLegalDelivery(false);
        illegalBall.setBatterRuns(0);
        illegalBall.setExtraRuns(1);
        illegalBall.setTotalRuns(1);

        when(geminiService.isCommentaryAvailable())
                .thenReturn(true);

        when(geminiService.generateCommentary(anyString()))
                .thenReturn(validAiResponse());

        service.generateCommentary(6L);

        List<BallCommentary> records = captureSavedRecords();

        assertEquals(6, records.size());

        assertEquals(
                BallCommentary.Source.FALLBACK,
                records.get(0).getSource());

        assertTrue(
                records.get(0).getCommentary()
                        .contains("Illegal delivery"));

        long aiCount = records.stream()
                .filter(record -> record.getSource() == BallCommentary.Source.AI)
                .count();

        assertEquals(5L, aiCount);
    }

    @Test
    void shouldRejectUnknownBall() {

        when(ballRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> service.generateCommentary(999L));

        verify(commentaryRepository, never())
                .saveAll(anyList());

        verifyNoInteractions(geminiService);
    }
}
