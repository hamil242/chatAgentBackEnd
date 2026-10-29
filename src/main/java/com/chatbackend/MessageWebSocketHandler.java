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

    private static final Logger LOGGER
            = LoggerFactory.getLogger(MessageWebSocketHandler.class);

    private final ObjectMapper objectMapper;

    private volatile WebSocketSession unitySession;

    public MessageWebSocketHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage message) {

        LOGGER.debug("WebSocket received from {}: {}", session.getId(), message.getPayload());
    }

    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        LOGGER.info("Unity WebSocket disconnected: {} ({})", session.getId(), status);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {

        unitySession = session;

        LOGGER.info("Unity WebSocket connected: {}", session.getId());
    }

    public void sendToUnity(CharacterResponse response) {

        WebSocketSession currentSession = unitySession;
        if (currentSession == null || !currentSession.isOpen()) {
            LOGGER.warn("Unity WebSocket is not connected.");
            return;
        }

        try {
            String json = objectMapper.writeValueAsString(response);
            currentSession.sendMessage(new TextMessage(json));

            LOGGER.debug("Sent response to Unity: {}", json);
        } catch (IOException e) {
            LOGGER.error("Failed to send response to Unity.", e);
        }
    }
}
