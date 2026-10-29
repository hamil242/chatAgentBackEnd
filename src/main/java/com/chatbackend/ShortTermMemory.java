package com.chatbackend;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class ShortTermMemory {

    private static final int MAX_EXCHANGES = 3;

    private final Deque<ConversationExchange> exchanges =
            new ArrayDeque<>();

    public synchronized void add(
            String userMessage,
            String aiResponse) {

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

    public synchronized List<ConversationExchange> getRecent() {
        return new ArrayList<>(exchanges);
    }

    public synchronized String getFormattedContext() {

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
