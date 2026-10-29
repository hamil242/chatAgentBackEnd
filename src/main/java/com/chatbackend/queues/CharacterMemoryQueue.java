package com.chatbackend.queues;

import java.time.Instant;
import java.util.Comparator;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.chatbackend.records.CharacterMemory;


@Service
public class CharacterMemoryQueue {

    private final PriorityBlockingQueue<CharacterMemory> queue =
        new PriorityBlockingQueue<>(
                11,
                Comparator.comparingDouble(CharacterMemory::importance)
                        .reversed()
        );
    private final AtomicLong nextId = new AtomicLong(1);

    public void enqueue(
            String type,
            String content,
            double importance,
            boolean longTerm) {

        long id = nextId.getAndIncrement();

        queue.offer(new CharacterMemory(
                id,
                type,
                content,
                importance,
                longTerm,
                Instant.now()
        ));
    }

    public String getTopContext(int limit) {
        return queue.stream()
                .sorted(Comparator
                        .comparingDouble(CharacterMemory::importance)
                        .reversed())
                .limit(limit)
                .map(content -> "- " + content.content())
                .collect(Collectors.joining("\n"));
    }
}
