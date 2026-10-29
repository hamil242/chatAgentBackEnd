package com.chatbackend.records;

import java.time.Instant;

public record CharacterMemory(
        long id,
        String type,
        String content,
        double importance,
        boolean longTerm,
        Instant createdAt
        ) {}
