package com.example.todoapp;

import java.time.Duration;
import java.time.ZonedDateTime;

/** Countdown view data; a date-only deadline expires at the next day's start. */
public record DeadlineCountdown(Long id, String title, java.time.LocalDate dueDate,
        long remainingMillis, String urgency, String remainingText) {

    public static DeadlineCountdown from(Todo todo, ZonedDateTime now) {
        var deadline = todo.getDueDate().plusDays(1).atStartOfDay(now.getZone());
        Duration remaining = Duration.between(now, deadline);
        long millis = Math.max(0, remaining.toMillis());
        long seconds = (millis + 999) / 1000;
        String urgency = millis <= Duration.ofHours(24).toMillis() ? "urgent"
                : millis <= Duration.ofDays(3).toMillis() ? "soon" : "safe";
        String text = "%d日 %02d時間 %02d分 %02d秒".formatted(
                seconds / 86400, seconds / 3600 % 24, seconds / 60 % 60, seconds % 60);
        return new DeadlineCountdown(todo.getId(), todo.getTitle(), todo.getDueDate(), millis,
                urgency, text);
    }
}
