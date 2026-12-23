
package com.krikbuzz.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

@Service
public class GeminiService {

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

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

        Map<String, Object> request = Map.of(
                "contents", List.of(
                        Map.of(
                                "parts", List.of(
                                        Map.of("text", prompt)))));

        try {

            Map<?, ?> response = restClient.post()
                    .uri("/models/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .body(request)
                    .retrieve()
                    .body(Map.class);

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

            List<?> parts = (List<?>) content.get("parts");

            if (parts == null || parts.isEmpty()) {
                throw new IllegalStateException(
                        "Gemini returned no text");
            }

            Map<?, ?> firstPart = (Map<?, ?>) parts.get(0);

            Object text = firstPart.get("text");

            if (!(text instanceof String result)
                    || result.isBlank()) {
                throw new IllegalStateException(
                        "Gemini returned empty text");
            }

            return result.trim();

        } catch (RestClientResponseException exception) {

            throw new IllegalStateException(
                    "Gemini API failed with HTTP "
                            + exception.getStatusCode().value(),
                    exception);
        }
    }
}
