package com.chatbackend.service;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

@Service
public class AuthTransactionService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long EXPIRY_SECONDS = 300;

    public record Transaction(
            String id,
            String pollingSecret,
            Instant expiresAt,
            String status,
            String subject,
            String email,
            String name,
            String appUserId,
            String accessToken
            ) {}

    private final Map<String, Transaction> transactions
            = new ConcurrentHashMap<>();

    public Transaction create() {
        String id = randomToken();
        String secret = randomToken();

        Transaction transaction = new Transaction(
                id,
                secret,
                Instant.now().plusSeconds(EXPIRY_SECONDS),
                "PENDING",
                null, // subject
                null, // email
                null, // name
                null, // appUserId
                null // accessToken
        );

        transactions.put(id, transaction);
        return transaction;
    }

    public Transaction find(String id) {
        Transaction transaction = transactions.get(id);

        if (transaction == null) {
            return null;
        }

        if (Instant.now().isAfter(transaction.expiresAt())
                && "PENDING".equals(transaction.status())) {
            transactions.remove(id);
            return null;
        }

        return transaction;
    }

    public boolean complete(
            String id,
            String subject,
            String email,
            String name,
            String appUserId,
            String accessToken) {

        Transaction current = find(id);

        if (current == null || !"PENDING".equals(current.status())) {
            return false;
        }

        Transaction completed = new Transaction(
                current.id(),
                current.pollingSecret(),
                current.expiresAt(),
                "COMPLETE",
                subject,
                email,
                name,
                appUserId,
                accessToken
        );

        return transactions.replace(id, current, completed);
    }

    public boolean verifySecret(Transaction transaction, String supplied) {
        if (transaction == null || supplied == null) {
            return false;
        }

        return MessageDigest.isEqual(
                transaction.pollingSecret().getBytes(
                        java.nio.charset.StandardCharsets.UTF_8),
                supplied.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8)
        );
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
