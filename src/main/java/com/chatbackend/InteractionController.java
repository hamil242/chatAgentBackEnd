package com.chatbackend;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.chatbackend.queues.CharacterConversationQueue;
import com.chatbackend.records.Interaction;
import com.chatbackend.service.CharacterThoughtService;
import com.chatbackend.service.ChatService;

@RestController
@RequestMapping("/interaction")
public class InteractionController {

    private static final Logger LOGGER
            = LoggerFactory.getLogger(InteractionController.class);

    private final ChatService chatService;
    private final CharacterConversationQueue characterConversationQueue;
    private final CharacterThoughtService characterThoughtService;

    public InteractionController(
            ChatService chatService,
            MessageWebSocketHandler webSocketHandler,
            CharacterConversationQueue characterConversationQueue,
            CharacterThoughtService characterThoughtService) {

        this.chatService = chatService;
        this.characterConversationQueue = characterConversationQueue;
        this.characterThoughtService = characterThoughtService;
    }

    @PostMapping
    public void interaction(@RequestBody Interaction interaction) {

        LOGGER.debug("Received interaction: {}", interaction);

        characterConversationQueue.enqueue(
                interaction.source(),
                interaction.type(),
                interaction.text(),
                interaction.gesture(),
                interaction.userId(),
                interaction.appUserId()
        );

        if (interaction.text() != null) {
            chatService.chat();
            characterThoughtService.onConversationActivity(interaction.appUserId());
        }
    }
}
