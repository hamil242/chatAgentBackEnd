package com.chatbackend.records;

import java.time.Instant;

public record Interaction(
        long id,
        String source,
        String type,
        String text,
        String gesture,
        String userId,
        String appUserId,
        Instant createdAt
        ) {}
