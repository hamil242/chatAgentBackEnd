package com.chatbackend;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.chatbackend.dao.AppUser;
import com.chatbackend.service.AppUserService;
import com.chatbackend.service.AppAccessTokenService;
import com.chatbackend.service.AuthTransactionService;

import jakarta.servlet.http.HttpServletRequest;

@RestController
public class LoginController {

    private final AuthTransactionService authTransactionService;
    private final AppUserService appUserService;
    private final AppAccessTokenService appAccessTokenService;

    public LoginController(
            AuthTransactionService authTransactionService,
            AppUserService appUserService,
            AppAccessTokenService appAccessTokenService) {
        this.authTransactionService = authTransactionService;
        this.appUserService = appUserService;
        this.appAccessTokenService = appAccessTokenService;
    }

    @GetMapping("/login/success")
    public Map<String, Object> loginSuccess(
            @AuthenticationPrincipal OidcUser user,
            HttpServletRequest request) {

        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Not logged in");
        }

        // Create the local account or update the existing one.
        AppUser appUser = appUserService.findOrCreate(
                user.getSubject(),
                user.getEmail(),
                user.getFullName());

        // Preserve the existing transaction-based login flow.
        var session = request.getSession(false);

        if (session != null) {
            Object id = session.getAttribute("AUTH_TRANSACTION_ID");

            if (id instanceof String transactionId) {
                String accessToken = appAccessTokenService.issue(
                        appUser.getId().toString());
                boolean completed = authTransactionService.complete(
                        transactionId,
                        user.getSubject(),
                        user.getEmail(),
                        user.getFullName(),
                        appUser.getId().toString(),
                        accessToken
                );

                if (completed) {
                    session.removeAttribute("AUTH_TRANSACTION_ID");
                }
            }
        }

        return Map.of(
                "authenticated", true,
                "appUserId", appUser.getId().toString(),
                "googleId", user.getSubject(),
                "email", user.getEmail(),
                "name", user.getFullName());
    }
}
