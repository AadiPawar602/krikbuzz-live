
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

        public String generateText(String prompt) {

                if (System.currentTimeMillis() < quotaBlockedUntil) {
                        throw new GeminiUnavailableException(
                                        "Gemini API quota is temporarily unavailable.");
                }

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

                                if (statusCode == 503 && attempt < MAX_ATTEMPTS) {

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
                        throw new IllegalStateException(
                                        "Gemini returned an empty response");
                }

                List<?> candidates = (List<?>) response.get("candidates");

                if (candidates == null || candidates.isEmpty()) {
                        throw new IllegalStateException(
                                        "Gemini returned no candidates");
                }

                Map<?, ?> candidate = (Map<?, ?>) candidates.get(0);
                Map<?, ?> content = (Map<?, ?>) candidate.get("content");

                if (content == null) {
                        throw new IllegalStateException(
                                        "Gemini returned no content");
                }

                List<?> parts = (List<?>) content.get("parts");

                if (parts == null || parts.isEmpty()) {
                        throw new IllegalStateException(
                                        "Gemini returned no text");
                }

                Map<?, ?> firstPart = (Map<?, ?>) parts.get(0);
                Object text = firstPart.get("text");

                if (!(text instanceof String result) || result.isBlank()) {
                        throw new IllegalStateException(
                                        "Gemini returned empty text");
                }

                return result.trim();
        }
}
