package com.chatbackend.service;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Provides a current, human-readable time snapshot for character prompts.
 */
@Service
public class TemporalAwarenessService {

    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter
            .ofPattern("EEEE, MMMM d, uuuu, h:mm a z");

    private final ZoneId timeZone;
    private final LocalTime sleepStart;
    private final LocalTime sleepEnd;

    public TemporalAwarenessService(
            @Value("${character.time-zone:America/Detroit}") ZoneId timeZone,
            @Value("${character.thought.sleep-start:00:00}") LocalTime sleepStart,
            @Value("${character.thought.sleep-end:08:00}") LocalTime sleepEnd) {

        this.timeZone = timeZone;
        this.sleepStart = sleepStart;
        this.sleepEnd = sleepEnd;
    }

    public String getCurrentContext() {
        ZonedDateTime now = ZonedDateTime.now(timeZone);

        return """
                Current local time: %s (%s)
                Time of day: %s.
                Usual sleep schedule: %s to %s.
                Current status: %s
                Use this as the real current time. Keep references to routines and activities appropriate to it; for example, do not treat the afternoon as morning or suggest waking up then unless the conversation establishes an unusual schedule.
                """
                .formatted(
                        DATE_TIME_FORMAT.format(now),
                        timeZone,
                        getTimeOfDay(now.toLocalTime()),
                        sleepStart,
                        sleepEnd,
                        getSleepStatus(now.toLocalTime()));
    }

    private String getSleepStatus(LocalTime time) {
        if (!isDuringSleepHours(time)) {
            return "awake.";
        }

        return "asleep. If this context accompanies a user message, the user is "
                + "waking her up; acknowledge and respond naturally to being woken, "
                + "without assuming she was already awake.";
    }

    private boolean isDuringSleepHours(LocalTime time) {
        if (sleepStart.equals(sleepEnd)) {
            return false;
        }

        if (sleepStart.isBefore(sleepEnd)) {
            return !time.isBefore(sleepStart) && time.isBefore(sleepEnd);
        }

        return !time.isBefore(sleepStart) || time.isBefore(sleepEnd);
    }

    private String getTimeOfDay(LocalTime time) {
        if (time.isBefore(LocalTime.of(5, 0))) {
            return "late night";
        }
        if (time.isBefore(LocalTime.NOON)) {
            return "morning";
        }
        if (time.isBefore(LocalTime.of(17, 0))) {
            return "afternoon";
        }
        if (time.isBefore(LocalTime.of(21, 0))) {
            return "evening";
        }
        return "night";
    }
}
