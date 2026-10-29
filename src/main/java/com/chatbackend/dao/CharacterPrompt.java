package com.chatbackend.dao;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.chatbackend.PromptFileLoader;

@Component
public class CharacterPrompt {

    private final String prompt;

    public CharacterPrompt(
            PromptFileLoader promptFileLoader,
            @Value("${character.prompt-file}") String promptFile) {

        this.prompt = promptFileLoader.load(promptFile);
    }

    public String getPrompt() {
        return prompt;
    }
}
