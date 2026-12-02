package com.NexLead.ai;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class GeminiLlmClient implements LlmClient {
    private static final int MAX_ATTEMPTS = 3;

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public GeminiLlmClient(
            @Value("${gemini.api-key:}") String apiKey,
            @Value("${gemini.model}") String model,
            @Value("${gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3_000);
        factory.setReadTimeout(15_000);
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    @Cacheable(cacheNames = "llmResponses", sync = true,
            key = "T(org.springframework.util.DigestUtils).md5DigestAsHex(#prompt.getBytes())")
    public String generate(String prompt) {
        if (apiKey.isBlank()) {
            throw new LlmUnavailableException("AI summary is not configured");
        }
        Map<String, Object> body =
                Map.of("contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))));

        for (int attempt = 1; ; attempt++) {
            try {
                JsonNode response = restClient.post()
                        .uri("/models/{model}:generateContent", model)
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(JsonNode.class);
                return extractText(response);
            } catch (HttpServerErrorException.ServiceUnavailable | HttpClientErrorException.TooManyRequests e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw new LlmUnavailableException("AI service is busy, try again shortly", e);
                }
                log.warn("LLM busy (attempt {}/{}): {}", attempt, MAX_ATTEMPTS, e.getStatusCode());
                pause(attempt * 500L);
            } catch (RestClientException e) {
                throw new LlmUnavailableException("AI service is unavailable", e);
            }
        }
    }

    private String extractText(JsonNode response) {
        StringBuilder text = new StringBuilder();
        if (response != null) {
            for (JsonNode part : response.path("candidates").path(0).path("content").path("parts")) {
                if (part.hasNonNull("text") && !part.path("thought").asBoolean(false)) {
                    text.append(part.get("text").asText());
                }
            }
        }
        if (text.toString().isBlank()) {
            throw new LlmUnavailableException("AI returned an empty response");
        }
        return text.toString().trim();
    }

    private void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmUnavailableException("Interrupted while waiting to retry", e);
        }
    }
}

