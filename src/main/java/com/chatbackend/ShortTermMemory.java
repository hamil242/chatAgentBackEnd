package com.chatbackend;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

@Service
public class ShortTermMemory {

    private static final int MAX_EXCHANGES = 3;

    private final Map<String, Deque<ConversationExchange>> exchangesByUser =
            new ConcurrentHashMap<>();

    public void add(
            String appUserId,
            String userMessage,
            String aiResponse) {

        Deque<ConversationExchange> exchanges = exchangesFor(appUserId);

        synchronized (exchanges) {
            exchanges.addLast(
                    new ConversationExchange(
                            userMessage,
                            aiResponse
                    )
            );

            while (exchanges.size() > MAX_EXCHANGES) {
                exchanges.removeFirst();
            }
        }
    }

    public List<ConversationExchange> getRecent(String appUserId) {
        Deque<ConversationExchange> exchanges = exchangesFor(appUserId);

        synchronized (exchanges) {
            return new ArrayList<>(exchanges);
        }
    }

    public String getFormattedContext(String appUserId) {
        Deque<ConversationExchange> exchanges = exchangesFor(appUserId);

        synchronized (exchanges) {
            if (exchanges.isEmpty()) {
                return "";
            }

            StringBuilder context = new StringBuilder();

            context.append("Recent conversation:\n\n");

            for (ConversationExchange exchange : exchanges) {

                context.append("User: ")
                        .append(exchange.userMessage())
                        .append("\n");

                context.append("AI: ")
                        .append(exchange.aiResponse())
                        .append("\n\n");
            }

            return context.toString();
        }
    }

    private Deque<ConversationExchange> exchangesFor(String appUserId) {
        if (appUserId == null || appUserId.isBlank()) {
            throw new IllegalArgumentException("appUserId is required");
        }

        return exchangesByUser.computeIfAbsent(
                appUserId,
                ignored -> new ArrayDeque<>());
    }
}
