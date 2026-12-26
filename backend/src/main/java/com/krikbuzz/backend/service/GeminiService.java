
package com.krikbuzz.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

@Service
public class GeminiService {

        private static final long QUOTA_COOLDOWN_MS = 30 * 60 * 1000L;

        private static final int MAX_ATTEMPTS = 3;

        private static final long INITIAL_RETRY_DELAY_MS = 1000L;

        private final RestClient restClient;
        private final String apiKey;
        private final String model;

        private volatile long quotaBlockedUntil = 0;

        public GeminiService(
                        @Value("${app.gemini.base-url}") String baseUrl,
                        @Value("${app.gemini.api-key}") String apiKey,
                        @Value("${app.gemini.model}") String model) {

                this.restClient = RestClient.builder()
                                .baseUrl(baseUrl)
                                .build();

                this.apiKey = apiKey;
                this.model = model;
        }

        // Plain-text generation for Ask Match and chat moderation.
        public String generateText(String prompt) {

                Map<String, Object> generationConfig = Map.of(
                                "responseMimeType", "text/plain");

                return generateContent(prompt, generationConfig);
        }

        // Structured JSON generation for ball-by-ball commentary.
        public String generateCommentary(String prompt) {

                Map<String, Object> responseSchema = Map.of(
                                "type", "OBJECT",
                                "properties", Map.of(
                                                "commentaries", Map.of(
                                                                "type", "ARRAY",
                                                                "items", Map.of(
                                                                                "type", "OBJECT",
                                                                                "properties", Map.of(
                                                                                                "seq", Map.of(
                                                                                                                "type",
                                                                                                                "INTEGER"),
                                                                                                "commentary", Map.of(
                                                                                                                "type",
                                                                                                                "STRING")),
                                                                                "required",
                                                                                List.of("seq", "commentary")))),
                                "required", List.of("commentaries"));

                Map<String, Object> generationConfig = Map.of(
                                "responseMimeType", "application/json",
                                "responseSchema", responseSchema);

                return generateContent(prompt, generationConfig);
        }

        // Shared Gemini request, retry and response extraction logic.
        private String generateContent(
                        String prompt,
                        Map<String, Object> generationConfig) {

                if (System.currentTimeMillis() < quotaBlockedUntil) {

                        throw new GeminiUnavailableException(
                                        "Gemini API quota is temporarily unavailable.");
                }

                Map<String, Object> request = Map.of(
                                "contents", List.of(
                                                Map.of(
                                                                "parts", List.of(
                                                                                Map.of("text", prompt)))),
                                "generationConfig", generationConfig);

                Map<?, ?> response = null;

                for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {

                        try {

                                response = restClient.post()
                                                .uri("/models/{model}:generateContent", model)
                                                .header("x-goog-api-key", apiKey)
                                                .body(request)
                                                .retrieve()
                                                .body(Map.class);

                                break;

                        } catch (RestClientResponseException exception) {

                                int statusCode = exception.getStatusCode().value();

                                String responseBody = exception.getResponseBodyAsString();

                                if (statusCode == 429) {

                                        quotaBlockedUntil = System.currentTimeMillis()
                                                        + QUOTA_COOLDOWN_MS;

                                        throw new GeminiUnavailableException(
                                                        "Gemini API failed with HTTP "
                                                                        + statusCode + ": " + responseBody,
                                                        exception);
                                }

                                if (statusCode == 503
                                                && attempt < MAX_ATTEMPTS) {

                                        long delay = INITIAL_RETRY_DELAY_MS
                                                        * (1L << (attempt - 1));

                                        try {

                                                Thread.sleep(delay);

                                        } catch (InterruptedException interruptedException) {

                                                Thread.currentThread().interrupt();

                                                throw new GeminiUnavailableException(
                                                                "Gemini retry interrupted.",
                                                                interruptedException);
                                        }

                                        continue;
                                }

                                throw new GeminiUnavailableException(
                                                "Gemini API failed with HTTP "
                                                                + statusCode + ": " + responseBody,
                                                exception);
                        }
                }

                if (response == null) {

                        throw new GeminiUnavailableException(
                                        "Gemini returned an empty response.");
                }

                List<?> candidates = (List<?>) response.get("candidates");

                if (candidates == null || candidates.isEmpty()) {

                        throw new GeminiUnavailableException(
                                        "Gemini returned no candidates.");
                }

                Map<?, ?> candidate = (Map<?, ?>) candidates.get(0);

                Map<?, ?> content = (Map<?, ?>) candidate.get("content");

                if (content == null) {

                        throw new GeminiUnavailableException(
                                        "Gemini returned no content.");
                }

                List<?> parts = (List<?>) content.get("parts");

                if (parts == null || parts.isEmpty()) {

                        throw new GeminiUnavailableException(
                                        "Gemini returned no text.");
                }

                StringBuilder generatedText = new StringBuilder();

                for (Object part : parts) {

                        if (part instanceof Map<?, ?> partMap) {

                                if (Boolean.TRUE.equals(partMap.get("thought"))) {
                                        continue;
                                }

                                Object text = partMap.get("text");

                                if (text instanceof String value) {
                                        generatedText.append(value);
                                }
                        }
                }

                String result = generatedText.toString().trim();

                if (result.isBlank()) {

                        throw new GeminiUnavailableException(
                                        "Gemini returned empty text.");
                }

                return result;
        }
}
