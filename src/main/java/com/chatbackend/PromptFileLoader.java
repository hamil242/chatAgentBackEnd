package com.chatbackend;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.stereotype.Component;

@Component
public class PromptFileLoader {

    public String load(String filePath) {
        try {
            return Files.readString(
                    Path.of(filePath),
                    StandardCharsets.UTF_8
            );
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Unable to load prompt file: " + filePath,
                    e
            );
        }
    }
}
