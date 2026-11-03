package com.chatbackend.queues;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.chatbackend.records.Interaction;

@Service
public class CharacterConversationQueue {

    private static final int MAX_INTERACTIONS = 5;

    private final Map<String, ArrayDeque<Interaction>> queuesByUser =
            new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);

    /**
     * Adds an interaction to the rolling conversation window. The oldest
     * interaction is removed when the queue is full.
     */
    public void enqueue(
            String source,
            String type,
            String text,
            String gesture,
            String userId,
            String appUserId) {

        ArrayDeque<Interaction> queue = queueFor(appUserId);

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

        synchronized (queue) {
            while (queue.size() >= MAX_INTERACTIONS) {
                queue.removeFirst();
            }

            queue.addLast(interaction);
        }
    }

    /**
     * Returns the newest interactions in chronological order. Does not remove
     * them from the queue.
     */
    public String getTopContext(String appUserId, int limit) {
        if (limit <= 0) {
            return "";
        }

        ArrayDeque<Interaction> queue = queueFor(appUserId);
        List<Interaction> snapshot;

        synchronized (queue) {
            snapshot = List.copyOf(queue);
        }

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
            String appUserId,
            Duration maxAge) {

        if (maxAge == null || maxAge.isNegative()) {
            throw new IllegalArgumentException(
                    "maxAge must not be null or negative");
        }

        Instant cutoff = Instant.now().minus(maxAge);

        ArrayDeque<Interaction> queue = queueFor(appUserId);
        List<Interaction> snapshot;

        synchronized (queue) {
            snapshot = List.copyOf(queue);
        }

        return snapshot.stream()
                .filter(interaction -> appUserId.equals(interaction.appUserId()))
                .filter(interaction -> interaction.createdAt() != null
                        && !interaction.createdAt().isBefore(cutoff))
                .toList();
    }

    /**
     * Formats only fresh interactions for CharacterThoughtService.
     */
    public String getCurrentConversationContext(
            String appUserId,
            Duration maxAge) {

        return getCurrentConversation(appUserId, maxAge).stream()
                .map(this::formatInteraction)
                .collect(Collectors.joining("\n"));
    }

    /**
     * Returns the newest interaction without removing it.
     */
    public Interaction getNewestInteraction(String appUserId) {
        ArrayDeque<Interaction> queue = queueFor(appUserId);

        synchronized (queue) {
            return queue.peekLast();
        }
    }

    /**
     * Returns the number of interactions currently retained.
     */
    public int size(String appUserId) {
        ArrayDeque<Interaction> queue = queueFor(appUserId);

        synchronized (queue) {
            return queue.size();
        }
    }

    private ArrayDeque<Interaction> queueFor(String appUserId) {
        if (appUserId == null || appUserId.isBlank()) {
            throw new IllegalArgumentException("appUserId is required");
        }

        return queuesByUser.computeIfAbsent(
                appUserId,
                ignored -> new ArrayDeque<>());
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
