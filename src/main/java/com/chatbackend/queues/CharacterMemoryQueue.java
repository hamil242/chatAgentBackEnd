package com.chatbackend.queues;

import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.chatbackend.records.CharacterMemory;


@Service
public class CharacterMemoryQueue {

    private final Map<String, PriorityBlockingQueue<CharacterMemory>> queues =
            new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong(1);

    public void enqueue(
            String appUserId,
            String type,
            String content,
            double importance,
            boolean longTerm) {

        requireAppUserId(appUserId);

        long id = nextId.getAndIncrement();

        queueFor(appUserId).offer(new CharacterMemory(
                id,
                type,
                content,
                importance,
                longTerm,
                Instant.now()
        ));
    }

    public String getTopContext(String appUserId, int limit) {
        requireAppUserId(appUserId);

        if (limit <= 0) {
            return "";
        }

        return queueFor(appUserId).stream()
                .sorted(Comparator
                        .comparingDouble(CharacterMemory::importance)
                        .reversed())
                .limit(limit)
                .map(content -> "- " + content.content())
                .collect(Collectors.joining("\n"));
    }

    private PriorityBlockingQueue<CharacterMemory> queueFor(String appUserId) {
        return queues.computeIfAbsent(
                appUserId,
                ignored -> new PriorityBlockingQueue<>(
                        11,
                        Comparator.comparingDouble(CharacterMemory::importance)
                                .reversed()));
    }

    private void requireAppUserId(String appUserId) {
        if (appUserId == null || appUserId.isBlank()) {
            throw new IllegalArgumentException("appUserId is required");
        }
    }
}
