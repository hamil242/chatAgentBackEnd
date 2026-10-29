package com.chatbackend;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import com.chatbackend.dao.CharacterPrompt;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class OpenRouterClient {

        private static final Logger LOGGER = LoggerFactory.getLogger(InteractionController.class);

        private final RestClient restClient;
        private final ObjectMapper objectMapper;
        private final CharacterPrompt characterPrompt;
        private final String chatPromptTemplate;

        private final String apiKey;
        private final String model;

        public OpenRouterClient(
                        ObjectMapper objectMapper,
                        CharacterPrompt characterPrompt,
                        PromptFileLoader promptFileLoader,
                        @Value("${openrouter.base-url}") String baseUrl,
                        @Value("${openrouter.api-key}") String apiKey,
                        @Value("${openrouter.model}") String model,
                        @Value("${character.chat-prompt-file}") String chatPromptFile) {

                this.objectMapper = objectMapper;
                this.characterPrompt = characterPrompt;
                this.apiKey = apiKey;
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

                List<Map<String, Object>> messages = new ArrayList<>();

                Map<String, Object> systemMessage = new HashMap<>();

                systemMessage.put(
                                "role",
                                "system");

                String fullSystemPrompt = chatPromptTemplate.formatted(
                                characterPrompt.getPrompt(),
                                temporalContext == null ? "" : temporalContext,
                                currentGesture == null || currentGesture.isBlank()
                                                ? "(No gesture was provided.)"
                                                : currentGesture,
                                memoryContext == null ? "" : memoryContext,
                                shortTermContext == null ? "" : shortTermContext,
                                internalThoughtContext == null ? "" : internalThoughtContext);

                systemMessage.put(
                                "content",
                                fullSystemPrompt);

                messages.add(systemMessage);

                // Current user message
                Map<String, Object> userMessageObject = new HashMap<>();

                userMessageObject.put(
                                "role",
                                "user");

                userMessageObject.put(
                                "content",
                                userMessage);

                messages.add(userMessageObject);

                // OpenRouter request body
                Map<String, Object> body = new HashMap<>();

                body.put(
                                "model",
                                model);

                body.put(
                                "messages",
                                messages);

                // Structured JSON response
                Map<String, Object> responseFormat = new HashMap<>();

                responseFormat.put(
                                "type",
                                "json_schema");

                Map<String, Object> jsonSchema = new HashMap<>();

                jsonSchema.put(
                                "name",
                                "character_response");

                jsonSchema.put(
                                "strict",
                                true);

                Map<String, Object> schema = new HashMap<>();

                schema.put(
                                "type",
                                "object");

                Map<String, Object> properties = new HashMap<>();

                Map<String, Object> dialogueProperty = new HashMap<>();

                dialogueProperty.put(
                                "type",
                                "string");

                Map<String, Object> intensityProperty = new HashMap<>();

                intensityProperty.put(
                                "type",
                                "number");

                Map<String, Object> tailReactionProperty = new HashMap<>();

                tailReactionProperty.put(
                                "type",
                                "string");

                properties.put(
                                "dialogue",
                                dialogueProperty);

                properties.put(
                                "intensity",
                                intensityProperty);

                properties.put(
                                "tailReaction",
                                tailReactionProperty);

                schema.put(
                                "properties",
                                properties);

                schema.put(
                                "required",
                                List.of(
                                                "dialogue",
                                                "intensity",
                                                "tailReaction"));

                schema.put(
                                "additionalProperties",
                                false);

                jsonSchema.put(
                                "schema",
                                schema);

                responseFormat.put(
                                "json_schema",
                                jsonSchema);

                body.put(
                                "response_format",
                                responseFormat);

                body.put(
                                "provider",
                                Map.of("zdr", true));

                LOGGER.debug("===Calling Open Router===");

                // Call OpenRouter
                String response = restClient.post()
                                .uri("/chat/completions")
                                .headers(headers -> {
                                        headers.setBearerAuth(apiKey);
                                        headers.setContentType(MediaType.APPLICATION_JSON);
                                })
                                .body(body)
                                .retrieve()
                                .body(String.class);

                LOGGER.debug("===Open Router Response Returned===");

                // Extract model response
                try {

                        JsonNode root = objectMapper.readTree(response);

                        JsonNode content = root.path("choices")
                                        .path(0)
                                        .path("message")
                                        .path("content");

                        if (content.isTextual() && !content.asText().isBlank()) {
                                return content.asText();
                        }

                        return response;

                } catch (JsonProcessingException e) {
                        return response;
                }
        }

        public String generateThought(String prompt) {

                List<Map<String, Object>> messages = new ArrayList<>();

                Map<String, Object> systemMessage = new HashMap<>();

                systemMessage.put(
                                "role",
                                "system");

                systemMessage.put(
                                "content",
                                prompt);

                messages.add(systemMessage);

                Map<String, Object> body = new HashMap<>();

                body.put(
                                "model",
                                model);

                body.put(
                                "messages",
                                messages);

                body.put(
                                "temperature",
                                0.9);

                Map<String, Object> responseFormat = new HashMap<>();

                responseFormat.put(
                                "type",
                                "json_schema");

                Map<String, Object> jsonSchema = new HashMap<>();

                jsonSchema.put(
                                "name",
                                "character_thought");

                jsonSchema.put(
                                "strict",
                                true);

                Map<String, Object> schema = new HashMap<>();

                schema.put(
                                "type",
                                "object");

                Map<String, Object> properties = new HashMap<>();

                properties.put(
                                "thought",
                                Map.of("type", "string"));

                properties.put(
                                "addToQueue",
                                Map.of("type", "boolean"));

                properties.put(
                                "type",
                                Map.of(
                                                "type",
                                                List.of("string", "null")));

                properties.put(
                                "memory",
                                Map.of(
                                                "type",
                                                List.of("string", "null")));

                properties.put(
                                "importance",
                                Map.of("type", "number"));

                properties.put(
                                "longTerm",
                                Map.of("type", "boolean"));

                schema.put(
                                "properties",
                                properties);

                schema.put(
                                "required",
                                List.of(
                                                "thought",
                                                "addToQueue",
                                                "type",
                                                "memory",
                                                "importance",
                                                "longTerm"));

                schema.put(
                                "additionalProperties",
                                false);

                jsonSchema.put(
                                "schema",
                                schema);

                responseFormat.put(
                                "json_schema",
                                jsonSchema);

                body.put(
                                "response_format",
                                responseFormat);

                body.put(
                                "provider",
                                Map.of("zdr", true));

                String response = restClient.post()
                                .uri("/chat/completions")
                                .headers(headers -> {
                                        headers.setBearerAuth(apiKey);
                                        headers.setContentType(MediaType.APPLICATION_JSON);
                                })
                                .body(body)
                                .retrieve()
                                .body(String.class);

                try {

                        JsonNode root = objectMapper.readTree(response);

                        JsonNode content = root.path("choices")
                                        .path(0)
                                        .path("message")
                                        .path("content");

                        if (content.isTextual() && !content.asText().isBlank()) {
                                return content.asText();
                        }

                        return response;

                } catch (JsonProcessingException e) {
                        return response;
                }

        }
}
