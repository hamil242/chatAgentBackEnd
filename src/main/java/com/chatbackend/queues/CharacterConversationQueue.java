package com.chatbackend.queues;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.chatbackend.records.Interaction;

@Service
public class CharacterConversationQueue {

    private static final int MAX_INTERACTIONS = 5;

    private final ArrayDeque<Interaction> queue = new ArrayDeque<>();
    private final AtomicLong nextId = new AtomicLong(1);

    /**
     * Adds an interaction to the rolling conversation window. The oldest
     * interaction is removed when the queue is full.
     */
    public synchronized void enqueue(
            String source,
            String type,
            String text,
            String gesture,
            String userId,
            String appUserId) {

        long id = nextId.getAndIncrement();
        Instant createdAt = Instant.now();

        Interaction interaction = new Interaction(
                id,
                source,
                type,
                text,
                gesture,
                userId,
                appUserId,
                createdAt
        );

        while (queue.size() >= MAX_INTERACTIONS) {
            queue.removeFirst();
        }

        queue.addLast(interaction);
    }

    /**
     * Returns the newest interactions in chronological order. Does not remove
     * them from the queue.
     */
    public synchronized String getTopContext(int limit) {
        if (limit <= 0) {
            return "";
        }

        List<Interaction> snapshot = List.copyOf(queue);

        int start = Math.max(0, snapshot.size() - limit);

        return snapshot.subList(start, snapshot.size())
                .stream()
                .map(this::formatInteraction)
                .collect(Collectors.joining("\n"));
    }

    /**
     * Returns interactions that are still within the freshness window.
     */
    public synchronized List<Interaction> getCurrentConversation(
            String userId,
            Duration maxAge) {

        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId is required");
        }

        if (maxAge == null || maxAge.isNegative()) {
            throw new IllegalArgumentException(
                    "maxAge must not be null or negative");
        }

        Instant cutoff = Instant.now().minus(maxAge);

        return queue.stream()
                .filter(interaction -> userId.equals(interaction.userId()))
                .filter(interaction -> interaction.createdAt() != null
                        && !interaction.createdAt().isBefore(cutoff))
                .toList();
    }

    /**
     * Formats only fresh interactions for CharacterThoughtService.
     */
    public String getCurrentConversationContext(
            String userId,
            Duration maxAge) {

        return getCurrentConversation(userId, maxAge).stream()
                .map(this::formatInteraction)
                .collect(Collectors.joining("\n"));
    }

    /**
     * Returns the newest interaction without removing it.
     */
    public synchronized Interaction getNewestInteraction() {
        return queue.peekLast();
    }

    /**
     * Returns the number of interactions currently retained.
     */
    public synchronized int size() {
        return queue.size();
    }

    private String formatInteraction(Interaction interaction) {
        String text = interaction.text() == null
                ? ""
                : interaction.text();

        String gesture = interaction.gesture() == null
                ? ""
                : interaction.gesture();

        String content = text;

        if (!gesture.isBlank()) {
            content += text.isBlank()
                    ? "Non-verbal gesture: " + gesture
                    : " (Non-verbal gesture: " + gesture + ")";
        }

        return "- [" + interaction.source()
                + "/" + interaction.type() + "] " + content;
    }
}
