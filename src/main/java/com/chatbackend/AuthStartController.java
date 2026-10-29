
package com.chatbackend;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import com.chatbackend.service.AuthTransactionService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
public class AuthStartController {

    private final AuthTransactionService service;

    public AuthStartController(AuthTransactionService service) {
        this.service = service;
    }

    @GetMapping("/auth/start")
    public String start(
            @RequestParam("transactionId") String transactionId,
            HttpServletRequest request) {

        var transaction = service.find(transactionId);

        if (transaction == null
                || !"PENDING".equals(transaction.status())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Invalid or expired login");
        }

        HttpSession session = request.getSession(true);
        session.setAttribute("AUTH_TRANSACTION_ID", transactionId);

        return "redirect:/oauth2/authorization/google";
    }
}
