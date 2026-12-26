package com.krikbuzz.commentary;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class GeminiCommentaryProvider implements CommentaryProvider {
    private static final String ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent?key=";
    private final String apiKey;
    private final String model;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    public GeminiCommentaryProvider(@Value("${ai.gemini.api-key:}") String apiKey,
                                    @Value("${ai.gemini.model:gemini-2.5-flash}") String model,
                                    ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.model = model;
        this.objectMapper = objectMapper;
    }

    @Override
    public String generate(DeliveryFacts facts) {
        if (apiKey.isBlank()) throw new IllegalStateException("AI commentary provider is not configured");
        String prompt = "Write one short cricket commentary line using only these stored delivery facts. " +
                "Do not add statistics or events. Reply with plain text only. Facts: " + facts;
        try {
            String body = objectMapper.writeValueAsString(Map.of("contents", List.of(
                    Map.of("parts", List.of(Map.of("text", prompt))))));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(ENDPOINT.formatted(model) + URLEncoder.encode(apiKey, StandardCharsets.UTF_8)))
                    .timeout(Duration.ofSeconds(6))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("AI commentary provider returned an error");
            }
            String text = objectMapper.readTree(response.body()).path("candidates").path(0)
                    .path("content").path("parts").path(0).path("text").asString("").trim();
            if (text.isEmpty() || text.length() > 500) {
                throw new IllegalStateException("AI commentary provider returned invalid content");
            }
            return text;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("AI commentary request was interrupted", exception);
        } catch (IOException exception) {
            throw new IllegalStateException("AI commentary provider is unavailable", exception);
        }
    }
}
