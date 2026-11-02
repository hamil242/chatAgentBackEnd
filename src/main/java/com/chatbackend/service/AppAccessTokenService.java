package com.chatbackend.service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

/**
 * Issues opaque credentials for the native client after its browser OAuth flow
 * completes. Tokens are deliberately short-lived and exist only in memory.
 */
@Service
public class AppAccessTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long EXPIRY_SECONDS = 86_400;

    private final Map<String, Token> tokens = new ConcurrentHashMap<>();

    public String issue(String appUserId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);

        String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.put(value, new Token(appUserId, Instant.now().plusSeconds(EXPIRY_SECONDS)));
        return value;
    }

    public String findAppUserId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        Token token = tokens.get(value);

        if (token == null) {
            return null;
        }

        if (Instant.now().isAfter(token.expiresAt())) {
            tokens.remove(value, token);
            return null;
        }

        return token.appUserId();
    }

    private record Token(String appUserId, Instant expiresAt) {
    }
}
