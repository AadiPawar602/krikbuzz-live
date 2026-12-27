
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

@Service
public class GroqService {

    private static final long DEFAULT_COOLDOWN_MS = 60_000L;

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    private final AtomicLong quotaBlockedUntil = new AtomicLong(0);

    public GroqService(
            @Value("${app.groq.base-url}") String baseUrl,
            @Value("${app.groq.api-key}") String apiKey,
            @Value("${app.groq.model}") String model) {

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();

        requestFactory.setConnectTimeout(5000);
        requestFactory.setReadTimeout(15000);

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

    public String generateText(String prompt) {

        if (!isAvailable()) {
            throw new GroqUnavailableException(
                    "Groq AI is temporarily unavailable.");
        }

        Map<String, Object> request = Map.of(
                "model", model,
                "messages", List.of(
                        Map.of(
                                "role", "user",
                                "content", prompt)),
                "temperature", 0,
                "max_completion_tokens", 512);

        try {

            Map<?, ?> response = restClient.post()
                    .uri("/chat/completions")
                    .headers(headers -> headers.setBearerAuth(apiKey))
                    .body(request)
                    .retrieve()
                    .body(Map.class);

            return extractText(response);

        } catch (RestClientResponseException exception) {

            int status = exception.getStatusCode().value();

            if (status == 429) {

                long cooldown = DEFAULT_COOLDOWN_MS;

                if (exception.getResponseHeaders() != null) {

                    String retryAfter = exception
                            .getResponseHeaders()
                            .getFirst("Retry-After");

                    if (retryAfter != null) {

                        try {
                            long seconds = Long.parseLong(retryAfter);

                            if (seconds > 0) {
                                cooldown = Math.max(
                                        cooldown,
                                        Math.multiplyExact(
                                                seconds, 1000L));
                            }

                        } catch (NumberFormatException
                                | ArithmeticException ignored) {
                            // Use the default cooldown.
                        }
                    }
                }

                long blockedUntil = System.currentTimeMillis() + cooldown;

                quotaBlockedUntil.accumulateAndGet(
                        blockedUntil, Math::max);
            }

            throw new GroqUnavailableException(
                    "Groq API failed with HTTP " + status,
                    exception);

        } catch (RestClientException exception) {

            throw new GroqUnavailableException(
                    "Unable to connect to Groq AI.",
                    exception);
        }
    }

    private String extractText(Map<?, ?> response) {

        if (response == null) {
            throw new GroqUnavailableException(
                    "Groq returned an empty response.");
        }

        if (!(response.get("choices") instanceof List<?> choices)
                || choices.isEmpty()) {

            throw new GroqUnavailableException(
                    "Groq returned no choices.");
        }

        if (!(choices.get(0) instanceof Map<?, ?> choice)) {

            throw new GroqUnavailableException(
                    "Groq returned an invalid choice.");
        }

        if (!(choice.get("message") instanceof Map<?, ?> message)) {

            throw new GroqUnavailableException(
                    "Groq returned no message.");
        }

        if (!(message.get("content") instanceof String content)
                || content.isBlank()) {

            throw new GroqUnavailableException(
                    "Groq returned empty text.");
        }

        return content.trim();
    }
}
