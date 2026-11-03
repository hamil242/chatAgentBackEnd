package com.chatbackend;

import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/session")
public class AuthSessionController {

    @GetMapping
    public Map<String, Object> currentSession(Authentication authentication) {
        return Map.of(
                "authenticated", true,
                "appUserId", authentication.getName());
    }
}
