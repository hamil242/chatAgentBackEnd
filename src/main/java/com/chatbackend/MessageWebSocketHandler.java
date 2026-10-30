package com.chatbackend;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import com.chatbackend.records.CharacterResponse;
import com.fasterxml.jackson.databind.ObjectMapper;

@Component
public class MessageWebSocketHandler extends TextWebSocketHandler {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(MessageWebSocketHandler.class);

    private final ObjectMapper objectMapper;

    private volatile WebSocketSession unitySession;

    public MessageWebSocketHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage message) {

        LOGGER.debug(
                "WebSocket received from {}: {}",
                session.getId(),
                message.getPayload());
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        unitySession = session;

        LOGGER.info(
                "Unity WebSocket connected: {}",
                session.getId());
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        // Only clear the session if this is still the active connection.
        if (session.equals(unitySession)) {
            unitySession = null;
        }

        LOGGER.info(
                "Unity WebSocket disconnected: {} (code={}, reason={})",
                session.getId(),
                status.getCode(),
                status.getReason());
    }

    public void sendToUnity(CharacterResponse response) {
        WebSocketSession currentSession = unitySession;

        if (currentSession == null || !currentSession.isOpen()) {
            LOGGER.warn("Unity WebSocket is not connected.");
            return;
        }

        try {
            String json = objectMapper.writeValueAsString(response);

            synchronized (currentSession) {
                if (!currentSession.isOpen()) {
                    LOGGER.warn("Unity WebSocket closed before response could be sent.");
                    return;
                }

                currentSession.sendMessage(new TextMessage(json));
            }

            LOGGER.debug("Sent response to Unity: {}", json);

        } catch (IOException e) {
            LOGGER.error("Failed to send response to Unity.", e);
        }
    }
}