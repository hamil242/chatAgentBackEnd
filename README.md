# Mem0 + OpenRouter Spring Boot Chat Backend

A minimal Spring Boot service that performs this flow:

    Client
      |
      v
    GET/POST /chat
      |
      +--> Mem0 search
      |      |
      |      v
      |   relevant memories
      |
      +--> OpenRouter
      |      |
      |      v
      |   assistant response
      |
      +--> Mem0 add conversation
      |
      v
    return response

The assistant response is also printed to the terminal.

## Requirements

- Java 25
- Gradle 9.x
- Mem0 Platform API key
- OpenRouter API key

Spring Boot 4.1.1 supports Java 17 through 26 and Gradle 8.x/9.x.

## Environment variables

macOS/Linux:

    export MEM0_API_KEY="m0-your-key"
    export OPENROUTER_API_KEY="sk-or-v1-your-key"

Optional:

    export MEM0_USER_ID="my-character"
    export MEM0_TOP_K="5"
    export OPENROUTER_MODEL="openai/gpt-5-mini"

## Private character configuration

Character-specific prompts and journals live in `config/`, which is ignored by Git. Before starting the application, create your private files from the tracked examples:

    cp config/character.txt.example config/character.txt
    cp config/chat-system-prompt.txt.example config/chat-system-prompt.txt
    cp config/thought-prompt.txt.example config/thought-prompt.txt

Use environment variables or `application.yml` to select a model and configure the private file locations. Never commit API keys, character prompts, or generated thought journals.

Then:

    ./gradlew bootRun

## Logging

The application uses Log4j2. Application logs default to `INFO`; debug logs,
which may contain user and model content, are disabled by default. Enable them
for a local troubleshooting session with:

    APP_LOG_LEVEL=DEBUG ./gradlew bootRun

Set `APP_LOG_LEVEL=INFO` (or omit it) to turn application debug logging back
off. `ROOT_LOG_LEVEL` separately controls framework and dependency logs.

If you do not have the Gradle wrapper yet:

    gradle bootRun

## Test with GET

    curl "http://localhost:8080/chat?message=Hello"

With a specific memory user:

    curl "http://localhost:8080/chat?userId=test-user&message=I%20like%20science%20fiction"

## Test with POST

    curl -X POST http://localhost:8080/chat       -H "Content-Type: application/json"       -d '{"userId":"test-user","message":"Hello, what do you remember about me?"}'

## What gets sent to the LLM

The OpenRouter request contains a system message similar to:

    You are a helpful AI character...

    Relevant memories from Mem0:
    - User likes science fiction.
    - User is working on a VR avatar.

And then the current user message is sent as the user message.

## Next step

Once this works, the natural next step is to separate the character configuration from the code:

- character system prompt
- Mem0 user/agent IDs
- OpenRouter model
- temperature
- conversation/session ID
- emotion extraction
- ElevenLabs TTS
- Unity/VRM client

That can all be added without changing the basic orchestration.

test deploy