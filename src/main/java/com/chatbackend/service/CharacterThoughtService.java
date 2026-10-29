package com.chatbackend.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.chatbackend.OpenRouterClient;
import com.chatbackend.PromptFileLoader;
import com.chatbackend.dao.CharacterPrompt;
import com.chatbackend.queues.CharacterConversationQueue;
import com.chatbackend.queues.CharacterMemoryQueue;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class CharacterThoughtService {

    private static final Logger LOGGER = LoggerFactory.getLogger(CharacterThoughtService.class);

    private final OpenRouterClient openRouterClient;
    private final ObjectMapper objectMapper;
    private final CharacterMemoryQueue memoryQueue;
    private final CharacterPrompt characterPrompt;
    private final CharacterConversationQueue characterConversationQueue;
    private final TaskScheduler taskScheduler;
    private final String thoughtPromptTemplate;
    private final TemporalAwarenessService temporalAwarenessService;

    @Value("${character.thought.enabled:false}")
    private boolean thoughtsEnabled;

    private final Map<String, ScheduledFuture<?>> pendingThoughts =
            new ConcurrentHashMap<>();

    @Value("${character.thought.quiet-period-ms:30000}")
    private long quietPeriodMs;

    @Value("${character.thought-file}")
    private String thoughtFile;

    @Value("${openrouter.model}")
    private String model;

    @Value("${character.thought.conversation-max-age-ms:600000}")
    private long conversationMaxAgeMs;

    @Value("${character.thought.sleep-start:00:00}")
    private LocalTime sleepStart;

    @Value("${character.thought.sleep-end:08:00}")
    private LocalTime sleepEnd;

    @Value("${character.thought.time-zone:America/Detroit}")
    private ZoneId timeZone;

    public CharacterThoughtService(
            OpenRouterClient openRouterClient,
            ObjectMapper objectMapper,
            CharacterMemoryQueue memoryQueue,
            CharacterPrompt characterPrompt,
            CharacterConversationQueue characterConversationQueue,
            TaskScheduler taskScheduler,
            PromptFileLoader promptFileLoader,
            TemporalAwarenessService temporalAwarenessService,
            @Value("${character.thought-prompt-file}") String thoughtPromptFile) {

        this.openRouterClient = openRouterClient;
        this.objectMapper = objectMapper;
        this.memoryQueue = memoryQueue;
        this.characterPrompt = characterPrompt;
        this.characterConversationQueue = characterConversationQueue;
        this.taskScheduler = taskScheduler;
        this.thoughtPromptTemplate = promptFileLoader.load(thoughtPromptFile);
        this.temporalAwarenessService = temporalAwarenessService;
    }

    /**
     * Schedules a thought for this user after their conversation has been quiet.
     * Activity from one user does not cancel another user's pending thought.
     */
    public void onConversationActivity(String userId) {
        if (!thoughtsEnabled) {
            return;
        }

        if (userId == null || userId.isBlank()) {
            LOGGER.warn("Cannot schedule thought: userId is missing.");
            return;
        }

        ScheduledFuture<?> previous = pendingThoughts.remove(userId);
        if (previous != null) {
            previous.cancel(false);
        }

        ScheduledFuture<?> scheduled = taskScheduler.schedule(
                () -> runThoughtSafely(userId),
                Instant.now().plusMillis(quietPeriodMs));

        if (scheduled != null) {
            pendingThoughts.put(userId, scheduled);
        }
    }

    /**
     * Autonomous thoughts are temporarily disabled because the scheduled
     * task has no user context. They can be restored once users are selected
     * individually and their memories are isolated.
     */
    @Scheduled(
            fixedDelayString = "${character.thought.interval-ms:900000}",
            initialDelayString = "${character.thought.interval-ms:900000}")
    public void generateThoughtScheduled() {
        if (!thoughtsEnabled || isSleeping()) {
            return;
        }

        LOGGER.debug(
                "Skipping autonomous thought: no user context is available.");
    }

    private boolean isSleeping() {
        if (sleepStart.equals(sleepEnd)) {
            return false;
        }

        LocalTime now = LocalTime.now(timeZone);

        if (sleepStart.isBefore(sleepEnd)) {
            return !now.isBefore(sleepStart) && now.isBefore(sleepEnd);
        }

        // Supports a window that crosses midnight, such as 22:00 to 08:00.
        return !now.isBefore(sleepStart) || now.isBefore(sleepEnd);
    }

    private void runThoughtSafely(String userId) {
        try {
            LOGGER.info("Generating character thought for user {}", userId);
            generateThought(userId);
        } catch (Exception e) {
            LOGGER.error(
                    "Character thought generation failed for user {}.",
                    userId,
                    e);
        } finally {
            pendingThoughts.remove(userId);
        }
    }

    /**
     * Allows a controller to manually trigger a thought for a specific user.
     */
    public void generateThoughtNow(String userId) throws Exception {
        requireUserId(userId);
        generateThought(userId);
    }

    private void generateThought(String userId) throws Exception {
        requireUserId(userId);

        String lastThought = readLastThought(userId);
        Duration maxAge = Duration.ofMillis(conversationMaxAgeMs);

        String conversationContext =
                characterConversationQueue.getCurrentConversationContext(
                        userId,
                        maxAge);

        // TODO: Make CharacterMemoryQueue user-specific before enabling
        // multiple accounts, otherwise this context is shared.
        String ongoingContext = memoryQueue.getTopContext(5);

        String prompt = buildPrompt(
                characterPrompt.getPrompt(),
                lastThought,
                conversationContext,
                ongoingContext,
                temporalAwarenessService.getCurrentContext());

        ThoughtResponse response = callModel(prompt);

        appendThought(userId, response.thought());

        if (response.addToQueue()
                && response.memory() != null
                && !response.memory().isBlank()) {

            // TODO: Add userId to CharacterMemoryQueue.enqueue().
            memoryQueue.enqueue(
                    response.type(),
                    response.memory(),
                    response.importance(),
                    response.longTerm());

            LOGGER.debug(
                    "Added character memory to the queue for user {}.",
                    userId);
        }
    }

    private void requireUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId is required");
        }
    }

    private String buildPrompt(
            String character,
            String lastThought,
            String currentContext,
            String ongoingContext,
            String temporalContext) {

        if (lastThought == null || lastThought.isBlank()) {
            lastThought = "(No previous thought is available.)";
        }

        if (currentContext == null || currentContext.isBlank()) {
            currentContext = "(No recent conversation is available.)";
        }

        if (ongoingContext == null || ongoingContext.isBlank()) {
            ongoingContext = "(No current memories or ongoing interests are available.)";
        }

        return thoughtPromptTemplate.formatted(
                character,
                lastThought,
                temporalContext,
                currentContext,
                ongoingContext);
    }

    private ThoughtResponse callModel(
            String prompt) throws Exception {

        /*
                 * Reuse the OpenRouter client already in your application.
         */
        String rawResponse = openRouterClient.generateThought(prompt);

        String json = stripCodeFence(rawResponse);

        LOGGER.debug("Parsing model thought response: {}", json);

        JsonNode root = objectMapper.readTree(json);

        String thought = root.path("thought").asText("");

        boolean addToQueue = root.path("addToQueue")
                .asBoolean(false);

        String type = root.path("type").isNull()
                ? null
                : root.path("type").asText(null);

        String memory = root.path("memory").isNull()
                ? null
                : root.path("memory").asText(null);

        double importance = root.path("importance")
                .asDouble(0.0);

        boolean longTerm = root.path("longTerm")
                .asBoolean(false);

        if (thought.isBlank()) {

            throw new IOException(
                    "The language model returned no thought: "
                    + rawResponse);
        }

        return new ThoughtResponse(
                thought.trim(),
                addToQueue,
                type,
                memory,
                importance,
                longTerm);
    }

    private String stripCodeFence(String response) throws IOException {
        if (response == null || response.isBlank()) {
            throw new IOException("The language model returned an empty response");
        }

        String value = response.trim();

        // Remove Markdown code fences if present.
        if (value.startsWith("```json")) {
            value = value.substring(7).trim();
        } else if (value.startsWith("```")) {
            value = value.substring(3).trim();
        }

        if (value.endsWith("```")) {
            value = value.substring(0, value.length() - 3).trim();
        }

        // Recover a JSON object if the model prepended stray text.
        int jsonStart = value.indexOf('{');

        if (jsonStart < 0) {
            throw new IOException(
                    "The language model response contains no JSON object: " + value);
        }

        value = value.substring(jsonStart).trim();

        return value;
    }

    private String readLastThought(String userId)
            throws IOException {

        Path path = thoughtJournalPath(userId);

        if (!Files.exists(path)) {
            return "";
        }

        String last = "";

        try (var lines = Files.lines(
                path,
                StandardCharsets.UTF_8)) {

            var iterator = lines.iterator();

            while (iterator.hasNext()) {

                String line = iterator.next();

                if (!line.isBlank()) {
                    last = line;
                }
            }
        }

        if (last.isBlank()) {
            return "";
        }

        JsonNode node = objectMapper.readTree(last);

        return node
                .path("thought")
                .asText("");
    }

    private void appendThought(
            String userId,
            String thought)
            throws IOException {

        Path path = thoughtJournalPath(userId);

        Path parent = path.toAbsolutePath()
                .getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        var record = objectMapper.createObjectNode();

        record.put(
                "timestamp",
                Instant.now().toString());

        record.put(
                "model",
                model);

        record.put(
                "thought",
                thought);

        Files.writeString(
                path,
                objectMapper.writeValueAsString(record)
                + System.lineSeparator(),
                StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.APPEND);
    }

    /**
     * Uses a separate journal file for each application user.
     * Example: thoughts-<user UUID>.jsonl
     */
    private Path thoughtJournalPath(String userId) {
        requireUserId(userId);

        Path configuredPath = Path.of(thoughtFile);
        String fileName = configuredPath.getFileName().toString();
        int extensionIndex = fileName.lastIndexOf('.');

        String baseName = extensionIndex > 0
                ? fileName.substring(0, extensionIndex)
                : fileName;
        String extension = extensionIndex > 0
                ? fileName.substring(extensionIndex)
                : ".jsonl";

        // User IDs are normally UUIDs; sanitize anyway before using in a path.
        String safeUserId = userId.replaceAll("[^a-zA-Z0-9_-]", "_");
        String userFileName = baseName + "-" + safeUserId + extension;

        Path parent = configuredPath.getParent();
        return parent == null
                ? Path.of(userFileName)
                : parent.resolve(userFileName);
    }

    private record ThoughtResponse(
            String thought,
            boolean addToQueue,
            String type,
            String memory,
            double importance,
            boolean longTerm) {

    }
}
