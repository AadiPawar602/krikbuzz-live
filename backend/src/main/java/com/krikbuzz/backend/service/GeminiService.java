
package com.krikbuzz.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class GeminiService {

        private static final long QUOTA_COOLDOWN_MS = 30 * 60 * 1000L;

        private static final long OUTAGE_COOLDOWN_MS = 60 * 1000L;

        private static final long COMMENTARY_INTERVAL_MS = 4 * 60 * 1000L;

        private static final Pattern RETRY_DELAY_PATTERN = Pattern.compile(
                        "\"retryDelay\"\\s*:\\s*\"(\\d+(?:\\.\\d+)?)s\"");

        private final RestClient restClient;
        private final String apiKey;
        private final String model;

        private final AtomicLong quotaBlockedUntil = new AtomicLong(0);

        private final AtomicLong nextCommentaryRequestAt = new AtomicLong(0);

        public GeminiService(
                        @Value("${app.gemini.base-url}") String baseUrl,
                        @Value("${app.gemini.api-key}") String apiKey,
                        @Value("${app.gemini.model}") String model) {

                SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();

                requestFactory.setConnectTimeout(5000);
                requestFactory.setReadTimeout(20000);

                this.restClient = RestClient.builder()
                                .baseUrl(baseUrl)
                                .requestFactory(requestFactory)
                                .build();

                this.apiKey = apiKey;
                this.model = model;
        }

        public boolean isAvailable() {

                return apiKey != null
                                && !apiKey.isBlank()
                                && System.currentTimeMillis() >= quotaBlockedUntil.get();
        }

        public boolean isCommentaryAvailable() {

                return isAvailable()
                                && System.currentTimeMillis() >= nextCommentaryRequestAt.get();
        }

        private boolean reserveCommentaryRequest() {

                while (isAvailable()) {

                        long now = System.currentTimeMillis();

                        long nextAllowed = nextCommentaryRequestAt.get();

                        if (now < nextAllowed) {
                                return false;
                        }

                        if (nextCommentaryRequestAt.compareAndSet(
                                        nextAllowed,
                                        now + COMMENTARY_INTERVAL_MS)) {

                                return true;
                        }
                }

                return false;
        }

        // Plain-text generation for Ask Match and moderation.
        public String generateText(String prompt) {

                Map<String, Object> generationConfig = Map.of(
                                "responseMimeType", "text/plain");

                return generateContent(prompt, generationConfig);
        }

        // Structured generation for ball-by-ball commentary.
        public String generateCommentary(String prompt) {

                if (!reserveCommentaryRequest()) {

                        throw new GeminiUnavailableException(
                                        "Gemini commentary request budget "
                                                        + "is temporarily unavailable.");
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
                                                                                List.of(
                                                                                                "seq",
                                                                                                "commentary")))),
                                "required", List.of("commentaries"));

                Map<String, Object> generationConfig = Map.of(
                                "responseMimeType", "application/json",
                                "responseSchema", responseSchema);

                return generateContent(prompt, generationConfig);
        }

        private String generateContent(
                        String prompt,
                        Map<String, Object> generationConfig) {

                if (!isAvailable()) {

                        throw new GeminiUnavailableException(
                                        "Gemini API is temporarily unavailable.");
                }

                Map<String, Object> request = Map.of(
                                "contents", List.of(
                                                Map.of(
                                                                "parts", List.of(
                                                                                Map.of("text", prompt)))),
                                "generationConfig", generationConfig);

                try {

                        Map<?, ?> response = restClient.post()
                                        .uri("/models/{model}:generateContent", model)
                                        .header("x-goog-api-key", apiKey)
                                        .body(request)
                                        .retrieve()
                                        .body(Map.class);

                        return extractText(response);

                } catch (RestClientResponseException exception) {

                        int statusCode = exception.getStatusCode().value();

                        if (statusCode == 429) {

                                long cooldown = resolveRetryDelay(exception);

                                blockRequests(cooldown);

                        } else if (statusCode >= 500) {

                                blockRequests(OUTAGE_COOLDOWN_MS);

                        } else if (statusCode == 401
                                        || statusCode == 403) {

                                blockRequests(QUOTA_COOLDOWN_MS);
                        }

                        throw new GeminiUnavailableException(
                                        "Gemini API failed with HTTP " + statusCode,
                                        exception);

                } catch (RestClientException exception) {

                        blockRequests(OUTAGE_COOLDOWN_MS);

                        throw new GeminiUnavailableException(
                                        "Unable to connect to Gemini API.",
                                        exception);
                }
        }

        private void blockRequests(long cooldownMs) {

                long blockedUntil = System.currentTimeMillis() + cooldownMs;

                quotaBlockedUntil.accumulateAndGet(
                                blockedUntil,
                                Math::max);
        }

        private long resolveRetryDelay(
                        RestClientResponseException exception) {

                long retryDelayMs = 0;

                if (exception.getResponseHeaders() != null) {

                        String retryAfter = exception
                                        .getResponseHeaders()
                                        .getFirst("Retry-After");

                        if (retryAfter != null) {

                                try {

                                        long seconds = Long.parseLong(retryAfter.trim());

                                        if (seconds > 0) {

                                                retryDelayMs = Math.multiplyExact(
                                                                seconds,
                                                                1000L);
                                        }

                                } catch (NumberFormatException
                                                | ArithmeticException ignored) {
                                        // Try the response body instead.
                                }
                        }
                }

                String responseBody = exception.getResponseBodyAsString();

                Matcher matcher = RETRY_DELAY_PATTERN.matcher(responseBody);

                while (matcher.find()) {

                        try {

                                double seconds = Double.parseDouble(matcher.group(1));

                                if (Double.isFinite(seconds)
                                                && seconds > 0
                                                && seconds < Long.MAX_VALUE / 2000.0) {

                                        long bodyDelay = (long) Math.ceil(seconds * 1000);

                                        retryDelayMs = Math.max(
                                                        retryDelayMs,
                                                        bodyDelay);
                                }

                        } catch (NumberFormatException ignored) {
                                // Use the default cooldown if necessary.
                        }
                }

                if (retryDelayMs <= 0
                                || retryDelayMs > Long.MAX_VALUE / 2) {

                        return QUOTA_COOLDOWN_MS;
                }

                // Add a small safety margin.
                return Math.max(
                                OUTAGE_COOLDOWN_MS,
                                retryDelayMs + 5000L);
        }

        private String extractText(Map<?, ?> response) {

                if (response == null) {

                        throw new GeminiUnavailableException(
                                        "Gemini returned an empty response.");
                }

                if (!(response.get("candidates") instanceof List<?> candidates)
                                || candidates.isEmpty()) {

                        throw new GeminiUnavailableException(
                                        "Gemini returned no candidates.");
                }

                if (!(candidates.get(0) instanceof Map<?, ?> candidate)) {

                        throw new GeminiUnavailableException(
                                        "Gemini returned an invalid candidate.");
                }

                if (!(candidate.get("content") instanceof Map<?, ?> content)) {

                        throw new GeminiUnavailableException(
                                        "Gemini returned no content.");
                }

                if (!(content.get("parts") instanceof List<?> parts)
                                || parts.isEmpty()) {

                        throw new GeminiUnavailableException(
                                        "Gemini returned no text.");
                }

                StringBuilder generatedText = new StringBuilder();

                for (Object part : parts) {

                        if (part instanceof Map<?, ?> partMap) {

                                if (Boolean.TRUE.equals(
                                                partMap.get("thought"))) {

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
