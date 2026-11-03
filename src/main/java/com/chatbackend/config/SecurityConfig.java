package com.chatbackend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AppAccessTokenAuthenticationFilter appAccessTokenAuthenticationFilter)
            throws Exception {

        http
                .csrf(csrf -> csrf
                        .ignoringRequestMatchers(
                                "/interaction",
                                "/api/auth/transactions",
                                "/api/auth/transactions/**"
                        )
                )
                .authorizeHttpRequests(auth -> auth
                        // Native API calls use the app access token, not the browser
                        // OAuth session or a user ID supplied in JSON.
                        .requestMatchers("/interaction").hasRole("USER")
                        .requestMatchers("/api/auth/session").hasRole("USER")
                        // These endpoints establish an authenticated session, so they
                        // must remain reachable before a user has logged in.
                        .requestMatchers(
                                "/api/auth/transactions",
                                "/api/auth/transactions/**",
                                "/auth/start",
                                "/login/success",
                                "/oauth2/**",
                                "/login/oauth2/**"
                        ).permitAll()
                        // Protect every application endpoint (including WebSocket
                        // handshakes) unless it is explicitly part of the login flow.
                        .anyRequest().authenticated()
                )
                .addFilterBefore(
                        appAccessTokenAuthenticationFilter,
                        AnonymousAuthenticationFilter.class)
                .oauth2Login(oauth ->
                        oauth.defaultSuccessUrl("/login/success", true)
                );

        return http.build();
    }
}
