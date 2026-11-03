package com.chatbackend.service;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.chatbackend.InteractionController;
import com.chatbackend.Mem0Client;
import com.chatbackend.MessageWebSocketHandler;
import com.chatbackend.OpenRouterClient;
import com.chatbackend.ShortTermMemory;
import com.chatbackend.queues.CharacterConversationQueue;
import com.chatbackend.queues.CharacterMemoryQueue;
import com.chatbackend.records.CharacterResponse;
import com.chatbackend.records.Interaction;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class ChatService {

        private static final Logger LOGGER = LoggerFactory.getLogger(InteractionController.class);

        private final Mem0Client mem0Client;
        private final OpenRouterClient openRouterClient;
        private final ObjectMapper objectMapper;
        private final ShortTermMemory shortTermMemory;
        private final CharacterMemoryQueue memoryQueue;
        private final CharacterConversationQueue characterConversationQueue;
        private final TemporalAwarenessService temporalAwarenessService;
        private final MessageWebSocketHandler webSocketHandler;

        public ChatService(
                        Mem0Client mem0Client,
                        OpenRouterClient openRouterClient,
                        ObjectMapper objectMapper,
                        ShortTermMemory shortTermMemory,
                        CharacterMemoryQueue memoryQueue,
                        CharacterConversationQueue characterConversationQueue,
                        TemporalAwarenessService temporalAwarenessService,
                        MessageWebSocketHandler webSocketHandler) {

                this.mem0Client = mem0Client;
                this.openRouterClient = openRouterClient;
                this.objectMapper = objectMapper;
                this.shortTermMemory = shortTermMemory;
                this.memoryQueue = memoryQueue;
                this.characterConversationQueue = characterConversationQueue;
                this.temporalAwarenessService = temporalAwarenessService;
                this.webSocketHandler = webSocketHandler;
        }

        public void chat(String appUserId) {

                Interaction interaction = characterConversationQueue
                                .getNewestInteraction(appUserId);

                // Long-term memory from Mem0
                String memoryContext;
                memoryContext = mem0Client.search(
                                interaction.text(),
                                interaction.appUserId());

                LOGGER.debug("Memory Context: {}", memoryContext);

                // Short-term conversation context
                String shortTermContext = shortTermMemory.getFormattedContext(
                                interaction.appUserId());

                LOGGER.debug("Short Term Context: {}", shortTermContext);

                // Character's current internal thoughts / working memory
                String internalThoughtContext = memoryQueue.getTopContext(
                                interaction.appUserId(),
                                5);

                LOGGER.debug("Internal Thought Context: {}", shortTermContext);

                // Send all context to the LLM
                String response = openRouterClient.chat(
                                interaction.text(),
                                memoryContext,
                                shortTermContext,
                                internalThoughtContext,
                                temporalAwarenessService.getCurrentContext(),
                                interaction.gesture());

                CharacterResponse characterResponse;

                try {

                        JsonNode root = objectMapper.readTree(response);

                        if (root.isArray()) {

                                if (root.isEmpty()) {
                                        throw new RuntimeException(
                                                        "OpenRouter returned an empty character response array.");
                                }

                                characterResponse = objectMapper.treeToValue(
                                                root.get(0),
                                                CharacterResponse.class);

                        } else {

                                characterResponse = objectMapper.treeToValue(
                                                root,
                                                CharacterResponse.class);
                        }

                } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                        throw new RuntimeException(
                                        "OpenRouter returned invalid character JSON: " + response,
                                        e);
                }

                // Add completed exchange to short-term memory
                shortTermMemory.add(
                                interaction.appUserId(),
                                interaction.text(),
                                characterResponse.dialogue());

                webSocketHandler.sendToUnity(characterResponse);

                // Store conversation in long-term memory
                if (!StringUtils.isBlank(interaction.text())) {
                        LOGGER.info("Saving Mem0 memory for appUserId={}, userId={}",
                                        interaction.appUserId(),
                                        interaction.userId());
                        mem0Client.addConversation(
                                        interaction.appUserId(),
                                        interaction.text(),
                                        characterResponse.dialogue());
                }
        }
}
