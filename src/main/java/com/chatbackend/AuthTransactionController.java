package com.chatbackend;

import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.chatbackend.service.AuthTransactionService;

@RestController
@RequestMapping("/api/auth/transactions")
public class AuthTransactionController {

    private final AuthTransactionService service;

    public AuthTransactionController(AuthTransactionService service) {
        this.service = service;
    }

    @PostMapping
    public Map<String, Object> create() {
        var transaction = service.create();

        String loginUrl = ServletUriComponentsBuilder
                .fromCurrentContextPath()
                .path("/auth/start")
                .queryParam("transactionId", transaction.id())
                .build()
                .toUriString();

        return Map.of(
                "transactionId", transaction.id(),
                "pollingSecret", transaction.pollingSecret(),
                "loginUrl", loginUrl,
                "expiresInSeconds", 300
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> poll(
            @PathVariable("id") String id,
            @RequestHeader(value = "X-Polling-Secret", required = false) String secret) {

        var transaction = service.find(id);

        if (transaction == null || !service.verifySecret(transaction, secret)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Transaction not found");
        }

        Map<String, Object> body = new HashMap<>();
        body.put("status", transaction.status());
        body.put("appUserId", transaction.appUserId());
        body.put("email", transaction.email());
        body.put("name", transaction.name());
        body.put("accessToken", transaction.accessToken());

        return ResponseEntity.ok(body);
    }

    @GetMapping("/../unused")
    public void unused() {
        // No endpoint here; this method is intentionally not used.
    }
}
