package com.chatbackend;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class Mem0Client {

        private final HttpClient httpClient;

        private final String baseUrl;
        private final String apiKey;
        private final String userId;
        private final int topK;

        public Mem0Client(
                        @Value("${mem0.base-url}") String baseUrl,
                        @Value("${mem0.api-key:}") String apiKey,
                        @Value("${mem0.user-id:default-user}") String userId,
                        @Value("${mem0.top-k:5}") int topK) {

                this.httpClient = HttpClient.newHttpClient();

                this.baseUrl = baseUrl;
                this.apiKey = apiKey;
                this.userId = userId;
                this.topK = topK;
        }

        public String search(String query, String requestedUserId) {

                String effectiveUserId = requestedUserId != null && !requestedUserId.isBlank()
                                ? requestedUserId
                                : userId;

                String body = """
                                {
                                  "query": "%s",
                                  "filters": {
                                    "user_id": "%s"
                                  },
                                  "top_k": %d
                                }
                                """.formatted(
                                escapeJson(query),
                                escapeJson(effectiveUserId),
                                topK);

                try {
                        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                                        .uri(URI.create(baseUrl + "/search"))
                                        .header("Content-Type", "application/json")
                                        .POST(HttpRequest.BodyPublishers.ofString(body));

                        addAuthentication(requestBuilder);

                        HttpResponse<String> response = httpClient.send(
                                        requestBuilder.build(),
                                        HttpResponse.BodyHandlers.ofString());

                        if (response.statusCode() >= 200
                                        && response.statusCode() < 300) {
                                return response.body();
                        }

                        throw new RuntimeException(
                                        "Mem0 search failed. HTTP "
                                                        + response.statusCode()
                                                        + ": "
                                                        + response.body());

                } catch (IOException e) {
                        throw new RuntimeException(
                                        "Unable to contact Mem0 at "
                                                        + baseUrl,
                                        e);
                } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(
                                        "Mem0 request was interrupted.",
                                        e);
                }
        }

        public void addMemory(
                        String userMessage,
                        String assistantMessage,
                        String requestedUserId) {

                String effectiveUserId = requestedUserId != null && !requestedUserId.isBlank()
                                ? requestedUserId
                                : userId;

                String body = """
                                {
                                  "messages": [
                                    {
                                      "role": "user",
                                      "content": "%s"
                                    },
                                    {
                                      "role": "assistant",
                                      "content": "%s"
                                    }
                                  ],
                                  "user_id": "%s"
                                }
                                """.formatted(
                                escapeJson(userMessage),
                                escapeJson(assistantMessage),
                                escapeJson(effectiveUserId));

                try {
                        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                                        .uri(URI.create(baseUrl + "/memories"))
                                        .header("Content-Type", "application/json")
                                        .POST(HttpRequest.BodyPublishers.ofString(body));

                        addAuthentication(requestBuilder);

                        HttpResponse<String> response = httpClient.send(
                                        requestBuilder.build(),
                                        HttpResponse.BodyHandlers.ofString());

                        System.out.println("Mem0 create status: " + response.statusCode());
                        System.out.println("Mem0 create response: " + response.body());
                        System.out.println("Mem0 requested user_id: " + effectiveUserId);

                        if (response.statusCode() < 200
                                        || response.statusCode() >= 300) {

                                throw new RuntimeException(
                                                "Mem0 memory creation failed. HTTP "
                                                                + response.statusCode()
                                                                + ": "
                                                                + response.body());
                        }

                } catch (IOException e) {
                        throw new RuntimeException(
                                        "Unable to contact Mem0 at "
                                                        + baseUrl,
                                        e);
                } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(
                                        "Mem0 request was interrupted.",
                                        e);
                }
        }

        private void addAuthentication(
                        HttpRequest.Builder builder) {

                if (apiKey != null && !apiKey.isBlank()) {
                        builder.header("X-API-Key", apiKey);
                }
        }

        public String getDefaultUserId() {
                return userId;
        }

        public void addConversation(
                        String requestedUserId,
                        String userMessage,
                        String assistantMessage) {

                addMemory(
                                userMessage,
                                assistantMessage,
                                requestedUserId);
        }

        private static String escapeJson(String value) {

                if (value == null) {
                        return "";
                }

                return value
                                .replace("\\", "\\\\")
                                .replace("\"", "\\\"")
                                .replace("\n", "\\n")
                                .replace("\r", "\\r")
                                .replace("\t", "\\t");
        }
}
