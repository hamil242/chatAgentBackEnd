package com.chatbackend.records;

public record CharacterResponse(
        String dialogue,
        double intensity,
        String tailReaction
) {
}
