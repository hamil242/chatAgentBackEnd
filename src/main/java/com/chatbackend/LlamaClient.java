package com.chatbackend;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class LlamaClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String model;
    private final String chatPromptTemplate;

    public LlamaClient(
            ObjectMapper objectMapper,
            PromptFileLoader promptFileLoader,
            @Value("${llama.base-url}") String baseUrl,
            @Value("${llama.model}") String model,
            @Value("${character.llama-chat-prompt-file}") String chatPromptFile) {

        this.objectMapper = objectMapper;
        this.model = model;
        this.chatPromptTemplate = promptFileLoader.load(chatPromptFile);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    public String chat(
            String userMessage,
            String memoryContext,
            String shortTermContext,
            String internalThoughtContext,
            String temporalContext,
            String currentGesture) {

        String systemPrompt = buildChatSystemPrompt(
                memoryContext,
                shortTermContext,
                internalThoughtContext,
                temporalContext,
                currentGesture);

        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.add(Map.of("role", "user", "content", valueOrDefault(userMessage, "")));

        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("temperature", 0.7);
        body.put("response_format", Map.of(
                "type", "json_schema",
                "json_schema", Map.of(
                        "name", "character_response",
                        "strict", true,
                        "schema", Map.of(
                                "type", "object",
                                "properties", Map.of(
                                        "dialogue", Map.of("type", "string"),
                                        "intensity", Map.of(
                                                "type", "number",
                                                "minimum", 0.0,
                                                "maximum", 1.0),
                                        "tailReaction", Map.of("type", "string")),
                                "required", List.of(
                                        "dialogue", "intensity", "tailReaction"),
                                "additionalProperties", false))));
        body.put("stream", false);

        return extractContent(postChatCompletion(body));
    }

    public String generateThought(String prompt) {
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", valueOrDefault(prompt, "")));

        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("messages", messages);
        body.put("temperature", 0.9);
        body.put("stream", false);

        return extractContent(postChatCompletion(body));
    }

    private String buildChatSystemPrompt(
            String memoryContext,
            String shortTermContext,
            String internalThoughtContext,
            String temporalContext,
            String currentGesture) {

        return chatPromptTemplate.formatted(
                valueOrDefault(temporalContext, "(Unknown)"),
                valueOrDefault(currentGesture, "(No gesture provided)"),
                valueOrDefault(memoryContext, "(No relevant memories)"),
                valueOrDefault(shortTermContext, "(No recent conversation)"),
                valueOrDefault(internalThoughtContext, "(No internal thoughts available)"));
    }

    private String postChatCompletion(Map<String, Object> body) {
        String response = restClient.post()
                .uri("/v1/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);

        if (response == null || response.isBlank()) {
            throw new IllegalStateException("Ollama returned an empty chat-completions response.");
        }

        return response;
    }

    private String extractContent(String response) {
        try {
            JsonNode root = objectMapper.readTree(response);
            JsonNode content = root.path("choices")
                    .path(0)
                    .path("message")
                    .path("content");

            if (content.isTextual() && !content.asText().isBlank()) {
                return content.asText();
            }

            throw new IllegalStateException(
                    "Ollama response did not contain choices[0].message.content. Response: " + response);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Ollama returned an invalid API response: " + response, e);
        }
    }

    private String valueOrDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
