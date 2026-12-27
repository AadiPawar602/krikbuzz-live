
package com.krikbuzz.backend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ChatModerationServiceTest {

    private GeminiService geminiService;
    private GroqService groqService;
    private ChatModerationService moderationService;

    @BeforeEach
    void setUp() {

        geminiService = mock(GeminiService.class);
        groqService = mock(GroqService.class);

        moderationService = new ChatModerationService(
                geminiService,
                groqService);

        when(groqService.isAvailable()).thenReturn(true);
    }

    @Test
    void shouldAllowMessageWhenGroqApproves() {

        when(groqService.generateText(anyString()))
                .thenReturn("ALLOW");

        assertTrue(moderationService.isMessageAllowed(
                "Great cricket match!"));

        verifyNoInteractions(geminiService);
    }

    @Test
    void shouldRejectMessageWhenGroqRejects() {

        when(groqService.generateText(anyString()))
                .thenReturn("REJECT");

        assertFalse(moderationService.isMessageAllowed(
                "You are a worthless idiot."));

        verifyNoInteractions(geminiService);
    }

    @Test
    void shouldFallbackToGeminiWhenGroqFails() {

        when(groqService.generateText(anyString()))
                .thenThrow(new GroqUnavailableException(
                        "Groq quota exhausted"));

        when(geminiService.generateText(anyString()))
                .thenReturn("ALLOW");

        assertTrue(moderationService.isMessageAllowed(
                "What a fantastic match!"));

        verify(geminiService).generateText(anyString());
    }

    @Test
    void shouldRejectWhenGeminiRejectsAfterGroqFailure() {

        when(groqService.generateText(anyString()))
                .thenThrow(new GroqUnavailableException(
                        "Groq unavailable"));

        when(geminiService.generateText(anyString()))
                .thenReturn("REJECT");

        assertFalse(moderationService.isMessageAllowed(
                "You are a worthless idiot."));

        verify(geminiService).generateText(anyString());
    }

    @Test
    void shouldFailClosedWhenBothProvidersFail() {

        when(groqService.generateText(anyString()))
                .thenThrow(new GroqUnavailableException(
                        "Groq unavailable"));

        when(geminiService.generateText(anyString()))
                .thenThrow(new GeminiUnavailableException(
                        "Gemini unavailable"));

        assertThrows(
                GeminiUnavailableException.class,
                () -> moderationService.isMessageAllowed(
                        "Great match!"));
    }

    @Test
    void shouldFallbackWhenGroqReturnsInvalidDecision() {

        when(groqService.generateText(anyString()))
                .thenReturn("UNKNOWN");

        when(geminiService.generateText(anyString()))
                .thenReturn("ALLOW");

        assertTrue(moderationService.isMessageAllowed(
                "Excellent batting!"));

        verify(geminiService).generateText(anyString());
    }

    @Test
    void shouldFailClosedWhenBothDecisionsAreInvalid() {

        when(groqService.generateText(anyString()))
                .thenReturn("UNKNOWN");

        when(geminiService.generateText(anyString()))
                .thenReturn("INVALID");

        assertThrows(
                GeminiUnavailableException.class,
                () -> moderationService.isMessageAllowed(
                        "Test message"));
    }

    @Test
    void shouldSkipGroqWhenUnavailable() {

        when(groqService.isAvailable())
                .thenReturn(false);

        when(geminiService.generateText(anyString()))
                .thenReturn("ALLOW");

        assertTrue(moderationService.isMessageAllowed(
                "India is playing well!"));

        verify(groqService, never())
                .generateText(anyString());

        verify(geminiService)
                .generateText(anyString());
    }

    @Test
    void shouldNormalizeValidModerationDecision() {

        when(groqService.generateText(anyString()))
                .thenReturn("  allow\n");

        assertTrue(moderationService.isMessageAllowed(
                "Amazing match!"));

        verifyNoInteractions(geminiService);
    }
}
